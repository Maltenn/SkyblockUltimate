//! Skyblock Ultimate launcher: a thin Tauri 2 shell over `sbu-launcher-core`.
//! Design: docs/launcher.md. Every rule lives in the core crate; this file wires it to the window.

#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod loopback;
mod own;
mod secrets;

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::time::{Duration, Instant};

use base64::Engine;
use std::sync::{Arc, Mutex};

use sbu_launcher_core::auth::{
    self, Account, AccountKind, AccountProvider, AuthError, MicrosoftAuth, OfflineAuth, ProviderStatus, Restored,
};
use sbu_launcher_core::fetch::{FetchError, Fetcher, HttpFetcher, Request};
use sbu_launcher_core::files::{self, GameLock};
use sbu_launcher_core::instance::{Action, GameDir};
use sbu_launcher_core::manifest::{ContentManifest, Kind, TrustedKeys};
use sbu_launcher_core::modules::{self, Choices, ModuleAccess, NoAccess, Skipped};
use sbu_launcher_core::targets::{self, Detected, Env, TargetKind};
use serde::{Deserialize, Serialize};
use tauri::{Emitter, Manager, State};

const VERSION: &str = env!("CARGO_PKG_VERSION");
/// Our Microsoft (Entra) app "Skyblock Ultimate". Public, not a secret; Mojang put it on the
/// Minecraft services allow list on 2026-12-19 (issue #80). `SBU_MSA_CLIENT_ID` at build time
/// overrides it (for a test app); an empty value switches Microsoft sign-in off.
const DEFAULT_MSA_CLIENT_ID: &str = "ede2a781-4681-4647-a818-7da3eba148eb";
const MSA_CLIENT_ID: Option<&str> = match option_env!("SBU_MSA_CLIENT_ID") {
    Some(id) => Some(id),
    None => Some(DEFAULT_MSA_CLIENT_ID),
};
const CONTENT_KEYS: &str = include_str!("../keys/content-keys.txt");
/// Keychain entry holding the Microsoft refresh token.
const REFRESH_KEY: &str = "microsoft-refresh";
/// The signed-in player's name, id and skin (no tokens), so the launcher can start the game without internet.
const PROFILE_FILE: &str = "account.json";
/// Signed manifests live on this repository's release `content-<channel>` (Launcher content workflow).
const MANIFEST_BASE: &str = "https://github.com/Maltenn/SkyblockUltimate/releases/download/content-";

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default, rename_all = "camelCase")]
struct Settings {
    target: Option<TargetKind>,
    channel: String,
    choices: Choices,
    official_dir: Option<PathBuf>,
    prism_dir: Option<PathBuf>,
    /// Highest serial installed from `stable` (older settings files kept one number for all).
    last_serial: u64,
    /// Highest serial installed per channel, so each channel has its own rollback floor.
    serials: BTreeMap<String, u64>,
    /// How much memory the game may use (-Xmx), in MiB.
    memory_mb: u32,
    /// The game window when it starts.
    window: GameWindow,
    /// What the launcher does once the game has started.
    on_play: OnPlay,
    /// The player's own JVM options (Settings > Advanced), checked by `launch::parse_jvm_args`.
    jvm_args: String,
}

/// Game window size on start (Settings sheet).
#[derive(Debug, Clone, Copy, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
enum GameWindow {
    /// Minecraft's own choice (its last size).
    #[default]
    Auto,
    Hd,
    FullHd,
    Fullscreen,
}

impl GameWindow {
    fn resolution(self) -> Option<(u32, u32)> {
        match self {
            GameWindow::Hd => Some((1280, 720)),
            GameWindow::FullHd => Some((1920, 1080)),
            _ => None,
        }
    }
}

/// The launcher window once the game is running.
#[derive(Debug, Clone, Copy, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
enum OnPlay {
    #[default]
    Stay,
    /// Minimized, and brought back when the game closes.
    Minimize,
    /// Closed a few seconds after the game starts (no play time or crash help then).
    Close,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            target: None,
            channel: "stable".into(),
            choices: Choices { modules: true, ..Default::default() },
            official_dir: None,
            prism_dir: None,
            last_serial: 0,
            serials: BTreeMap::new(),
            memory_mb: targets::DEFAULT_MAX_MEMORY_MB,
            window: GameWindow::Auto,
            on_play: OnPlay::Stay,
            jvm_args: String::new(),
        }
    }
}

impl Settings {
    /// The rollback floor for `channel`: the highest serial installed from it. `stable` also counts the
    /// one number that older settings files kept.
    fn seen_serial(&self, channel: &str) -> u64 {
        let old = if channel == "stable" { self.last_serial } else { 0 };
        self.serials.get(channel).copied().unwrap_or(0).max(old)
    }

    fn note_serial(&mut self, channel: &str, serial: u64) {
        let seen = self.seen_serial(channel).max(serial);
        self.serials.insert(channel.to_owned(), seen);
        if channel == "stable" {
            self.last_serial = seen;
        }
    }

    /// Memory in MiB as the settings sheet offers it: whole GiB, 2 to 16.
    fn memory(mb: u32) -> u32 {
        (mb.clamp(2048, 16384) / 1024) * 1024
    }

    /// Reads settings.json one value at a time: something this version does not know (a newer launcher's
    /// file, an edit by hand) costs that value only, not all of them. `None` when it is no settings file.
    fn read(bytes: &[u8]) -> Option<Settings> {
        let bytes = bytes.strip_prefix(b"\xef\xbb\xbf").unwrap_or(bytes);
        let saved: serde_json::Map<String, serde_json::Value> = serde_json::from_slice(bytes).ok()?;
        let mut good = serde_json::Map::new();
        let mut settings = Settings::default();
        for (key, value) in saved {
            let mut next = good.clone();
            next.insert(key, value);
            if let Ok(read) = serde_json::from_value(serde_json::Value::Object(next.clone())) {
                settings = read;
                good = next;
            }
        }
        settings.memory_mb = Settings::memory(settings.memory_mb);
        Some(settings)
    }

    /// The saved settings, or the defaults. A damaged file is kept beside the new one.
    fn load(path: &Path) -> Settings {
        let Ok(bytes) = std::fs::read(path) else { return Settings::default() };
        Settings::read(&bytes).unwrap_or_else(|| {
            let _ = std::fs::copy(path, files::beside(path, ".damaged"));
            Settings::default()
        })
    }
}

/// A sign-in in the browser that is not finished yet.
struct SignIn {
    /// Its page; gone once the browser came back.
    url: Option<String>,
    deadline: Instant,
}

const SIGN_IN_TIME: Duration = Duration::from_secs(300);

struct AppState {
    data_dir: PathBuf,
    settings: Mutex<Settings>,
    fetcher: Arc<dyn Fetcher>,
    /// Bytes every answer brought since the launcher started; the page turns it into a download speed.
    received: Arc<AtomicU64>,
    microsoft: MicrosoftAuth,
    account: Mutex<Option<Account>>,
    /// The account above is the saved profile from an earlier start (no game token yet): the launcher started
    /// without internet. It lets the installed game start; a real sign-in replaces it once Microsoft answers.
    account_saved: AtomicBool,
    prepared: Mutex<Option<own::Prepared>>,
    /// The game we started in own mode, while it runs.
    game: Mutex<Option<std::process::Child>>,
    /// The player pressed Stop: how the game ends then is no crash.
    stopped: AtomicBool,
    /// Held during an install, a repair or the way to a started game.
    busy: Mutex<()>,
    sign_in: Mutex<Option<SignIn>>,
    /// How the last sign-in ended, for a second click that waited for the same one.
    signed_in: Mutex<Result<AccountView, String>>,
}

impl AppState {
    /// One install, repair or start at a time.
    fn work(&self) -> Result<std::sync::MutexGuard<'_, ()>, String> {
        match self.busy.try_lock() {
            Ok(guard) => Ok(guard),
            Err(std::sync::TryLockError::Poisoned(p)) => Ok(p.into_inner()),
            Err(std::sync::TryLockError::WouldBlock) => Err("Still working on the files. Wait a moment.".into()),
        }
    }
    /// Keeps the sign-in for the next start. Best effort: without the keychain the player signs in again.
    fn remember(&self, account: Account) -> AccountView {
        let view = AccountView { name: account.name.clone(), kind: account.kind };
        // Before the token changes: `restore_account` may be at work and must not take this one for the saved one.
        self.account_saved.store(false, Ordering::SeqCst);
        if let Some(token) = &account.refresh_token {
            let _ = auth::save_token(&secrets::Keychain, REFRESH_KEY, token);
        }
        if account.kind == AccountKind::Microsoft {
            // Name, id and skin only: tokens are never serialized (`Account`).
            if let Ok(bytes) = serde_json::to_vec(&account) {
                let _ = std::fs::create_dir_all(&self.data_dir);
                let _ = sbu_launcher_core::instance::write_atomic(&self.data_dir.join(PROFILE_FILE), &bytes);
            }
        }
        *self.account.lock().unwrap() = Some(account);
        view
    }
    /// The account cannot play any more, for one because its Game Pass ended: the saved profile must not start the
    /// game offline either. The sign-in is kept, and the Sign in button asks for another account.
    fn drop_profile(&self) {
        let _ = std::fs::remove_file(self.data_dir.join(PROFILE_FILE));
        self.account_saved.store(false, Ordering::SeqCst);
        *self.account.lock().unwrap() = None;
    }
    /// Forgets the player: keychain token, saved profile and the account in memory.
    fn forget(&self) {
        let _ = auth::delete_token(&secrets::Keychain, REFRESH_KEY);
        let _ = std::fs::remove_file(self.data_dir.join(PROFILE_FILE));
        self.account_saved.store(false, Ordering::SeqCst);
        *self.account.lock().unwrap() = None;
    }
    fn settings_path(&self) -> PathBuf {
        self.data_dir.join("settings.json")
    }
    fn save(&self, settings: &Settings) -> Result<(), String> {
        std::fs::create_dir_all(&self.data_dir).map_err(|e| e.to_string())?;
        sbu_launcher_core::instance::write_atomic(&self.settings_path(), &serde_json::to_vec_pretty(settings).unwrap())
            .map_err(|e| e.to_string())
    }
    fn detected(&self, settings: &Settings) -> Detected {
        let mut d = targets::detect(&Env::current());
        if settings.official_dir.is_some() {
            d.official = settings.official_dir.clone();
        }
        if settings.prism_dir.is_some() {
            d.prism = settings.prism_dir.clone();
        }
        d
    }
}

/// Reads `file://` URLs from disk in debug builds (dev manifests); everything else goes to HTTP.
/// Counts the bytes that arrive, for the speed under the progress blocks.
struct AppFetcher(HttpFetcher, Arc<AtomicU64>);

impl Fetcher for AppFetcher {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        if cfg!(debug_assertions)
            && let Request::Get { url, .. } = request
            && let Some(path) = url.strip_prefix("file:///")
        {
            let path = if cfg!(windows) { path.to_string() } else { format!("/{path}") };
            return std::fs::read(&path).map_err(|e| FetchError::Network { url: url.clone(), message: e.to_string() });
        }
        let body = self.0.send(request)?;
        self.1.fetch_add(body.len() as u64, Ordering::Relaxed);
        Ok(body)
    }
}

/// Notes whether any request failed: an answer that still came then came from the copy on disk.
struct Watched<'a> {
    inner: &'a dyn Fetcher,
    failed: AtomicBool,
}

impl Fetcher for Watched<'_> {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        let answer = self.inner.send(request);
        if answer.is_err() {
            self.failed.store(true, Ordering::Relaxed);
        }
        answer
    }
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Overview {
    version: &'static str,
    dev_build: bool,
    detected: Detected,
    settings: Settings,
    microsoft: ProviderStatus,
    /// Own mode can be used: approved sign-in, or a development build (offline account).
    own_available: bool,
    /// Own mode has been installed once (the play button says Play, not Install).
    installed: bool,
    /// The game this launcher started still runs (the page may have been reloaded meanwhile).
    running: bool,
    account: Option<AccountView>,
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
struct AccountView {
    name: String,
    kind: sbu_launcher_core::auth::AccountKind,
}

#[tauri::command]
fn overview(state: State<AppState>) -> Overview {
    let settings = state.settings.lock().unwrap().clone();
    Overview {
        version: VERSION,
        dev_build: cfg!(debug_assertions),
        detected: state.detected(&settings),
        microsoft: state.microsoft.status(),
        own_available: state.microsoft.status() == ProviderStatus::Ready || cfg!(debug_assertions),
        installed: own::Paths::new(&state.data_dir).game_dir.join(".sbu-launcher").join("managed.json").is_file(),
        running: state.game.lock().unwrap().is_some(),
        account: state.account.lock().unwrap().as_ref().map(|a| AccountView { name: a.name.clone(), kind: a.kind }),
        settings,
    }
}

/// The signed-in player's skin as a PNG data URL, for the head next to their name. Skins are
/// cached by texture id (a skin URL never changes content), so the head shows offline too.
/// `None` for offline accounts and when the skin cannot be had; the page then draws its own face.
#[tauri::command]
async fn player_skin(app: tauri::AppHandle) -> Option<String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        let url = state.account.lock().unwrap().as_ref()?.skin_url.clone()?;
        let id = url.rsplit('/').next().filter(|id| !id.is_empty() && id.chars().all(|c| c.is_ascii_alphanumeric()))?;
        let path = state.data_dir.join("skins").join(format!("{id}.png"));
        let is_png = |bytes: &Vec<u8>| bytes.starts_with(b"\x89PNG\r\n\x1a\n");
        let bytes = match std::fs::read(&path).ok().filter(is_png) {
            Some(bytes) => bytes,
            None => {
                // Only a picture is kept, or an error page would be the head for good.
                let bytes = state.fetcher.get(&url).ok().filter(is_png)?;
                if std::fs::create_dir_all(path.parent()?).is_ok() {
                    let _ = files::write_atomic(&path, &bytes);
                }
                bytes
            }
        };
        Some(format!("data:image/png;base64,{}", base64::engine::general_purpose::STANDARD.encode(&bytes)))
    })
    .await
    .ok()
    .flatten()
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct ManifestView {
    channel: String,
    serial: u64,
    minecraft: String,
    fabric_loader: String,
    files: Vec<FileView>,
    /// The server could not be asked: this is the last list that came, checked again against its signature.
    offline: bool,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct FileView {
    id: String,
    kind: Kind,
    version: String,
    license: String,
    optional: bool,
    enabled: bool,
    /// Ids this one does not run without.
    needs: Vec<String>,
}

/// The signed mod list, and whether it is the saved copy because the server could not be asked.
/// The copy is kept with its signature and checked again each time (`fetch_or_saved`); nothing unsigned is used.
fn fetch_manifest(state: &AppState) -> Result<(ContentManifest, bool), String> {
    if cfg!(debug_assertions)
        && let Some(path) = std::env::var_os("SBU_DEV_MANIFEST")
    {
        let bytes = std::fs::read(&path).map_err(|e| format!("{}: {e}", PathBuf::from(&path).display()))?;
        return ContentManifest::parse_unsigned(&bytes).map(|m| (m, false)).map_err(|e| e.to_string());
    }
    let keys = TrustedKeys::parse(CONTENT_KEYS).map_err(|e| e.to_string())?;
    if keys.is_empty() {
        return Err(if cfg!(debug_assertions) {
            "Nothing published yet. Developers: set SBU_DEV_MANIFEST (launcher\\dev-run.ps1).".into()
        } else {
            "Nothing to install yet: the first release isn't out.".into()
        });
    }
    let (channel, last_serial) = {
        let s = state.settings.lock().unwrap();
        (s.channel.clone(), s.seen_serial(&s.channel))
    };
    let url = format!("{MANIFEST_BASE}{channel}/launcher-{channel}.json");
    let cache = state.data_dir.join("content").join(format!("launcher-{channel}.json"));
    let watched = Watched { inner: state.fetcher.as_ref(), failed: AtomicBool::new(false) };
    let manifest = ContentManifest::fetch_or_saved(&watched, &url, &cache, &keys, last_serial)?;
    // A validly signed list for another channel must not stand in for this one.
    if manifest.channel != channel {
        return Err(format!("The {channel} mod list is for \"{}\".", manifest.channel));
    }
    Ok((manifest, watched.failed.load(Ordering::Relaxed)))
}

#[tauri::command]
async fn load_manifest(app: tauri::AppHandle) -> Result<ManifestView, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        let (manifest, offline) = fetch_manifest(&state)?;
        let choices = state.settings.lock().unwrap().choices.clone();
        let view = ManifestView {
            channel: manifest.channel.clone(),
            serial: manifest.serial,
            minecraft: manifest.minecraft.clone(),
            fabric_loader: manifest.fabric_loader.clone(),
            files: manifest
                .files
                .iter()
                .map(|f| FileView {
                    id: f.id.clone(),
                    kind: f.kind,
                    version: f.version.clone(),
                    license: f.license.clone(),
                    optional: f.optional,
                    needs: f.needs.clone(),
                    enabled: !f.optional || choices.enabled.get(&f.id).copied().unwrap_or(f.default_on),
                })
                .collect(),
            offline,
        };
        Ok(view)
    })
    .await
    .map_err(|e| e.to_string())?
}

#[tauri::command]
fn set_target(state: State<AppState>, target: TargetKind) -> Result<(), String> {
    let mut s = state.settings.lock().unwrap();
    s.target = Some(target);
    state.save(&s)
}

/// Memory for the game in MiB, 2 to 16 GiB in whole GiB (Settings sheet).
#[tauri::command]
fn set_memory(state: State<AppState>, mb: u32) -> Result<u32, String> {
    let mb = Settings::memory(mb);
    let mut s = state.settings.lock().unwrap();
    s.memory_mb = mb;
    state.save(&s)?;
    Ok(mb)
}

#[tauri::command]
fn set_window(state: State<AppState>, window: GameWindow) -> Result<(), String> {
    let mut s = state.settings.lock().unwrap();
    s.window = window;
    state.save(&s)
}

#[tauri::command]
fn set_on_play(state: State<AppState>, on_play: OnPlay) -> Result<(), String> {
    let mut s = state.settings.lock().unwrap();
    s.on_play = on_play;
    state.save(&s)
}

/// Saves the player's JVM options after checking them; returns them tidied (one space apart).
#[tauri::command]
fn set_jvm_args(state: State<AppState>, text: String) -> Result<String, String> {
    let args = sbu_launcher_core::launch::parse_jvm_args(&text)?;
    let mut s = state.settings.lock().unwrap();
    s.jvm_args = args.join(" ");
    state.save(&s)?;
    Ok(s.jvm_args.clone())
}

#[tauri::command]
fn set_choice(state: State<AppState>, id: String, enabled: bool) -> Result<(), String> {
    let mut s = state.settings.lock().unwrap();
    s.choices.enabled.insert(id, enabled);
    state.save(&s)
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
struct Progress {
    step: String,
    done: usize,
    total: usize,
    /// Bytes received since the launcher started (see `AppState::received`).
    bytes: u64,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct InstallReport {
    target: TargetKind,
    game_dir: PathBuf,
    downloaded: Vec<String>,
    kept: usize,
    removed: Vec<String>,
    conflicts: Vec<String>,
    skipped: Vec<Skipped>,
    next_step: String,
    /// No server could be asked; the installed files were used as they are.
    offline: bool,
}

#[tauri::command]
async fn install(app: tauri::AppHandle) -> Result<InstallReport, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        let _work = state.work()?;
        // Never while the game runs, whoever started it (docs/launcher.md §4).
        let _lock = GameLock::take(&own::Paths::new(&state.data_dir).lock()).map_err(|e| e.to_string())?;
        install_blocking(&app)
    })
    .await
    .map_err(|e| e.to_string())?
}

fn emit_progress(app: &tauri::AppHandle, step: &str, done: usize, total: usize) {
    let bytes = app.state::<AppState>().received.load(Ordering::Relaxed);
    let _ = app.emit("install-progress", Progress { step: step.into(), done, total, bytes });
}

fn install_blocking(app: &tauri::AppHandle) -> Result<InstallReport, String> {
    let state = app.state::<AppState>();
    let progress = |step: &str, done: usize, total: usize| emit_progress(app, step, done, total);
    let settings = state.settings.lock().unwrap().clone();
    let target = settings.target.ok_or("Choose where to install first.")?;
    // Asked for every time: the launcher may have been open for days.
    // While the server is down this is the saved list already; an error left over is one the player must hear.
    let (manifest, offline) = fetch_manifest(&state)?;
    let detected = state.detected(&settings);

    progress("Preparing the profile", 0, 0);
    let (game_dir, next_step) = match target {
        TargetKind::Official => {
            let mc = detected.official.clone().ok_or("The official Minecraft Launcher was not found on this PC.")?;
            let url = targets::fabric_profile_url(&manifest.minecraft, &manifest.fabric_loader);
            let fabric = state.fetcher.get(&url).map_err(|e| e.to_string())?;
            let game_dir = state.data_dir.join("profiles").join("official");
            targets::install_official_profile(&mc, &fabric, &game_dir, &now_iso()).map_err(|e| e.to_string())?;
            (
                game_dir,
                "Open the Minecraft Launcher, pick the \"Skyblock Ultimate\" profile and press Play.".to_string(),
            )
        }
        TargetKind::Prism => {
            let prism = detected.prism.clone().ok_or("Prism Launcher was not found on this PC.")?;
            let game_dir = targets::install_prism_instance(&prism, &manifest.minecraft, &manifest.fabric_loader)
                .map_err(|e| e.to_string())?;
            (
                game_dir,
                "Open Prism Launcher (restart it if it was open) and start the \"Skyblock Ultimate\" instance."
                    .to_string(),
            )
        }
        TargetKind::Own => {
            if !(state.microsoft.status() == ProviderStatus::Ready || cfg!(debug_assertions)) {
                return Err("Coming once Microsoft approves our sign-in.".into());
            }
            let paths = own::Paths::new(&state.data_dir);
            let prepared = own::prepare(
                &paths,
                state.fetcher.as_ref(),
                &manifest.minecraft,
                &manifest.fabric_loader,
                offline,
                &|step, done, total| progress(step, done, total),
            )?;
            *state.prepared.lock().unwrap() = Some(prepared);
            (paths.game_dir, "Ready to play.".to_string())
        }
    };

    let access: &dyn ModuleAccess = &NoAccess;
    let selection = modules::select(&manifest, &settings.choices, access).map_err(|e| e.to_string())?;
    let game = GameDir::new(&game_dir);
    let plan = game.plan(&selection, manifest.serial).map_err(|e| e.to_string())?;
    let mut report = InstallReport {
        target,
        game_dir: game_dir.clone(),
        downloaded: vec![],
        kept: 0,
        removed: vec![],
        conflicts: vec![],
        skipped: selection.skipped.clone(),
        next_step,
        offline,
    };
    for action in &plan.actions {
        match action {
            Action::Keep { .. } | Action::Adopt { .. } => report.kept += 1,
            Action::Download { selected } => {
                report.downloaded.push(format!("{} {}", selected.file.id, selected.file.version))
            }
            Action::Remove { file } => report.removed.push(file.clone()),
            Action::Conflict { file, .. } => report.conflicts.push(file.clone()),
        }
    }
    let managed = game
        .apply(&plan, state.fetcher.as_ref(), &mut |done, total| progress("Downloading", done, total))
        .map_err(|e| e.to_string())?;
    if target == TargetKind::Own {
        game.mark_complete(&manifest.minecraft, &manifest.fabric_loader, &managed);
    }
    {
        let mut s = state.settings.lock().unwrap();
        s.note_serial(&manifest.channel, manifest.serial);
        state.save(&s)?;
    }
    progress("Done", 1, 1);
    Ok(report)
}

#[derive(Serialize, Clone)]
#[serde(rename_all = "camelCase")]
struct GameExit {
    code: Option<i32>,
    diagnosis: Option<sbu_launcher_core::crash::Diagnosis>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Started {
    pid: u32,
    /// Started from the installed files without asking any server (the page says "Offline").
    offline: bool,
    /// Why the update did not arrive, when the game was started with what was already installed.
    not_updated: Option<String>,
}

/// Own mode: install or update, then start the game; an update that fails does not keep a whole installed game
/// from starting. `game-exit` follows when it stops, with what went wrong if it crashed.
#[tauri::command]
async fn play(app: tauri::AppHandle) -> Result<Started, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        let _work = state.work()?;
        let paths = own::Paths::new(&state.data_dir);
        let lock = GameLock::take(&paths.lock()).map_err(|e| e.to_string())?;
        // A game that just ended lets go of the lock a moment before its watcher has noticed.
        for _ in 0..20 {
            if state.game.lock().unwrap().is_none() {
                break;
            }
            std::thread::sleep(Duration::from_millis(100));
        }
        let account = account_for_play(&app)?;
        let (offline, not_updated) = match install_blocking(&app) {
            Ok(report) => (report.offline, None),
            Err(why) => {
                let progress = |step: &str, done: usize, total: usize| emit_progress(&app, step, done, total);
                let Some(installed) = own::prepare_installed(&paths, state.fetcher.as_ref(), &progress) else {
                    return Err(why);
                };
                *state.prepared.lock().unwrap() = Some(installed);
                (false, Some(why))
            }
        };
        let settings = state.settings.lock().unwrap().clone();
        let extra = sbu_launcher_core::launch::parse_jvm_args(&settings.jvm_args)
            .map_err(|e| format!("Java arguments (Settings): {e}"))?;
        let options = own::Options {
            max_memory_mb: settings.memory_mb,
            extra_jvm: &extra,
            resolution: settings.window.resolution(),
            fullscreen: settings.window == GameWindow::Fullscreen,
        };
        let child = {
            let prepared = state.prepared.lock().unwrap();
            let prepared = prepared.as_ref().ok_or("The game is not prepared.")?;
            own::start(&paths, prepared, &account, &options, VERSION, lock)?
        };
        let pid = child.id();
        state.stopped.store(false, Ordering::SeqCst);
        *state.game.lock().unwrap() = Some(child);
        let started = std::time::SystemTime::now();
        let watcher = app.clone();
        std::thread::spawn(move || watch_game(&watcher, &paths, started));
        match settings.on_play {
            OnPlay::Stay => {}
            OnPlay::Minimize => {
                if let Some(w) = app.get_webview_window("main") {
                    let _ = w.minimize();
                }
            }
            OnPlay::Close => {
                // Give Java a moment to come up; the game keeps running without us.
                let app = app.clone();
                std::thread::spawn(move || {
                    std::thread::sleep(Duration::from_secs(4));
                    // A game that stopped at once needs us to say why.
                    if app.state::<AppState>().game.lock().unwrap().is_some() {
                        app.exit(0);
                    }
                });
            }
        }
        Ok(Started { pid, offline, not_updated })
    })
    .await
    .map_err(|e| e.to_string())?
}

/// The signed-in account with a game token that lasts. One lives about a day; the launcher may have been open
/// longer, and Hypixel would answer "Invalid session".
fn account_for_play(app: &tauri::AppHandle) -> Result<Account, String> {
    let state = app.state::<AppState>();
    let account = state.account.lock().unwrap().clone().ok_or("Sign in first.")?;
    if account.kind != AccountKind::Microsoft || !account.is_stale() {
        return Ok(account);
    }
    match state.microsoft.refresh(&account) {
        Ok(fresh) => {
            if state.account.lock().unwrap().is_none() {
                return Err("Sign in first.".into()); // signed out meanwhile
            }
            state.remember(fresh.clone());
            Ok(fresh)
        }
        Err(e @ AuthError::Expired) => {
            state.forget();
            let _ = app.emit("account-changed", ());
            Err(e.to_string())
        }
        // Mojang or Microsoft is down, but the token we have still works.
        Err(_) if !account.is_expired() => Ok(account),
        Err(e) if e.cannot_play() => {
            state.drop_profile();
            let _ = app.emit("account-changed", ());
            Err(e.to_string())
        }
        // No internet at all: the installed game starts for singleplayer; servers need a sign-in anyway.
        Err(AuthError::Fetch(FetchError::Network { .. })) => Ok(offline_ready(account)),
        Err(e) => Err(e.to_string()),
    }
}

/// An account without a valid game token, for a start with no internet: Minecraft needs some token text.
fn offline_ready(mut account: Account) -> Account {
    if account.access_token.is_empty() {
        account.access_token = "0".into();
    }
    account
}

/// The profile saved at the last sign-in, when the keychain still has its refresh token.
fn saved_account(data_dir: &Path) -> Option<Account> {
    let bytes = std::fs::read(data_dir.join(PROFILE_FILE)).ok()?;
    let mut account: Account = serde_json::from_slice(&bytes).ok()?;
    if account.kind != AccountKind::Microsoft || account.name.is_empty() || account.uuid.is_empty() {
        return None;
    }
    account.refresh_token = Some(auth::load_token(&secrets::Keychain, REFRESH_KEY)?);
    account.access_token.clear();
    account.expires_at = 0;
    Some(account)
}

fn watch_game(app: &tauri::AppHandle, paths: &own::Paths, started: std::time::SystemTime) {
    let state = app.state::<AppState>();
    let code = loop {
        std::thread::sleep(std::time::Duration::from_millis(500));
        let mut game = state.game.lock().unwrap();
        let Some(child) = game.as_mut() else { break None };
        match child.try_wait() {
            Ok(Some(status)) => {
                *game = None;
                break status.code();
            }
            Ok(None) => {}
            Err(_) => {
                *game = None;
                break None;
            }
        }
    };
    let report = own::newest_crash_report(paths, started);
    let mut diagnosis = if state.stopped.load(Ordering::SeqCst) {
        None
    } else {
        let log = own::read_text(&paths.logs.join("game.log")).unwrap_or_default();
        sbu_launcher_core::crash::diagnose(&log, report.as_ref().map(|r| r.1.as_str()), code)
    };
    if let (Some(d), Some((path, _))) = (diagnosis.as_mut(), report.as_ref())
        && d.report.is_none()
    {
        d.report = Some(path.to_string_lossy().into_owned());
    }
    if state.settings.lock().unwrap().on_play == OnPlay::Minimize
        && let Some(w) = app.get_webview_window("main")
    {
        let _ = w.unminimize();
        let _ = w.set_focus();
    }
    let _ = app.emit("game-exit", GameExit { code, diagnosis });
}

#[tauri::command]
fn stop_game(state: State<AppState>) -> Result<(), String> {
    if let Some(child) = state.game.lock().unwrap().as_mut() {
        state.stopped.store(true, Ordering::SeqCst);
        child.kill().map_err(|e| e.to_string())?;
    }
    Ok(())
}

#[tauri::command]
fn open_log(state: State<AppState>) -> Result<(), String> {
    let path = own::Paths::new(&state.data_dir).logs.join("game.log");
    tauri_plugin_opener::open_path(path, None::<&str>).map_err(|e| e.to_string())
}

/// Opens the game folder of own mode (mods, screenshots, config) in the file manager.
#[tauri::command]
fn open_folder(state: State<AppState>) -> Result<(), String> {
    let dir = own::Paths::new(&state.data_dir).game_dir;
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    tauri_plugin_opener::open_path(dir, None::<&str>).map_err(|e| e.to_string())
}

/// The player's look in the game: worn or waiting, and the saved ones (Look page).
#[tauri::command]
fn styles(state: State<AppState>) -> sbu_launcher_core::style::Styles {
    sbu_launcher_core::style::load(&own::Paths::new(&state.data_dir).game_dir)
}

/// Leaves a style for the game's next start. Returns whether the game runs now, so the page can say so.
#[tauri::command]
fn wear_style(state: State<AppState>, code: String) -> Result<bool, String> {
    let id = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_or(0, |t| t.as_nanos());
    sbu_launcher_core::style::request(&own::Paths::new(&state.data_dir).game_dir, &format!("{id:x}"), &code)?;
    Ok(state.game.lock().unwrap().is_some())
}

#[tauri::command]
async fn sign_in_microsoft(app: tauri::AppHandle) -> Result<AccountView, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        {
            let mut current = state.sign_in.lock().unwrap();
            if let Some(sign_in) = current.as_mut() {
                // Clicked again, mostly because the tab was closed: the same page once more.
                sign_in.deadline = Instant::now() + SIGN_IN_TIME;
                let url = sign_in.url.clone();
                drop(current);
                if let Some(url) = url {
                    open_browser(&url)?;
                }
                while state.sign_in.lock().unwrap().is_some() {
                    std::thread::sleep(Duration::from_millis(100));
                }
                return state.signed_in.lock().unwrap().clone();
            }
            *current = Some(SignIn { url: None, deadline: Instant::now() + SIGN_IN_TIME });
        }
        // The saved sign-in first: it may only have waited for the internet.
        let result = match auth::restore(&state.microsoft, &secrets::Keychain, REFRESH_KEY) {
            Restored::SignedIn(account) => Ok(state.remember(*account)),
            // No connection at all: the page in the browser would not come up either.
            Restored::NotNow(e @ FetchError::Network { .. }) => Err(e.to_string()),
            _ => sign_in_with_browser(&state),
        };
        *state.signed_in.lock().unwrap() = result.clone();
        *state.sign_in.lock().unwrap() = None;
        result
    })
    .await
    .map_err(|e| e.to_string())?
}

fn open_browser(url: &str) -> Result<(), String> {
    tauri_plugin_opener::open_url(url, None::<&str>).map_err(|e| format!("Your browser didn't open: {e}"))
}

fn sign_in_with_browser(state: &AppState) -> Result<AccountView, String> {
    let start = state.microsoft.begin().map_err(|e| e.to_string())?;
    let listener = loopback::Listener::bind()?;
    if let Some(sign_in) = state.sign_in.lock().unwrap().as_mut() {
        sign_in.url = start.browser_url.clone();
    }
    open_browser(start.browser_url.as_deref().ok_or("Microsoft sign-in has no page.")?)?;
    let first = Instant::now() + SIGN_IN_TIME;
    let deadline = || state.sign_in.lock().unwrap().as_ref().map_or(first, |s| s.deadline);
    let answer = listener.wait(&start.state, deadline)?;
    if let Some(sign_in) = state.sign_in.lock().unwrap().as_mut() {
        sign_in.url = None;
    }
    let account = state.microsoft.finish(&start, &answer.code, &answer.state).map_err(|e| e.to_string())?;
    Ok(state.remember(account))
}

#[tauri::command]
fn sign_in_offline(state: State<AppState>, name: String) -> Result<AccountView, String> {
    if !cfg!(debug_assertions) {
        return Err("Offline accounts exist only in development builds.".into());
    }
    let start = OfflineAuth.begin().map_err(|e| e.to_string())?;
    let account = OfflineAuth.finish(&start, &name, "").map_err(|e| e.to_string())?;
    let view = AccountView { name: account.name.clone(), kind: account.kind };
    *state.account.lock().unwrap() = Some(account);
    Ok(view)
}

#[tauri::command]
fn sign_out(state: State<AppState>) {
    let was = state.account.lock().unwrap().clone();
    if was.is_some_and(|a| a.kind == AccountKind::Microsoft) {
        state.forget();
    } else {
        *state.account.lock().unwrap() = None;
    }
}

/// Signs back in from the keychain's refresh token, in the background, at start.
fn restore_account(app: tauri::AppHandle) {
    std::thread::spawn(move || {
        let state = app.state::<AppState>();
        if state.microsoft.status() != ProviderStatus::Ready {
            return;
        }
        for n in 0.. {
            std::thread::sleep(Duration::from_secs(auth::restore_wait(n)));
            if state.account.lock().unwrap().is_some() && !state.account_saved.load(Ordering::SeqCst) {
                return; // the player was faster
            }
            if state.sign_in.lock().unwrap().is_some() {
                continue; // that one may still fail, without a connection for one
            }
            match auth::restore(&state.microsoft, &secrets::Keychain, REFRESH_KEY) {
                Restored::SignedIn(account) => {
                    if state.account.lock().unwrap().is_none() || state.account_saved.load(Ordering::SeqCst) {
                        state.remember(*account);
                        let _ = app.emit("account-changed", ());
                    }
                    return;
                }
                // Microsoft said the sign-in is over: the saved profile goes too.
                Restored::Nothing if state.account_saved.load(Ordering::SeqCst) => {
                    state.forget();
                    let _ = app.emit("account-changed", ());
                    return;
                }
                Restored::Refused(e) if e.cannot_play() && state.account_saved.load(Ordering::SeqCst) => {
                    state.drop_profile();
                    let _ = app.emit("account-changed", ());
                    return;
                }
                Restored::NotNow(e) if n < 4 || e.is_passing() => {}
                // The Sign in button then says what is wrong.
                _ => return,
            }
        }
    });
}

fn now_iso() -> String {
    // Seconds precision is enough for the launcher profile's "created" and "lastUsed".
    let secs = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
    let days = secs / 86_400;
    let (y, m, d) = civil_from_days(days as i64);
    let rem = secs % 86_400;
    format!("{y:04}-{m:02}-{d:02}T{:02}:{:02}:{:02}.000Z", rem / 3600, rem / 60 % 60, rem % 60)
}

/// Days since 1970-01-01 to a calendar date (Howard Hinnant's algorithm).
fn civil_from_days(z: i64) -> (i64, u32, u32) {
    let z = z + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z.rem_euclid(146_097);
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = (doy - (153 * mp + 2) / 5 + 1) as u32;
    let m = if mp < 10 { mp + 3 } else { mp - 9 } as u32;
    (yoe + era * 400 + i64::from(m <= 2), m, d)
}

fn main() {
    tauri::Builder::default()
        .plugin(tauri_plugin_opener::init())
        .setup(|app| {
            let data_dir = app.path().app_data_dir()?;
            let settings = Settings::load(&data_dir.join("settings.json"));
            let received = Arc::new(AtomicU64::new(0));
            let fetcher: Arc<dyn Fetcher> = Arc::new(AppFetcher(
                HttpFetcher::new(&format!("SkyblockUltimateLauncher/{VERSION}")),
                received.clone(),
            ));
            let microsoft =
                MicrosoftAuth::new(MSA_CLIENT_ID.map(str::to_string), loopback::REDIRECT_URI, fetcher.clone());
            // Shown at once and usable offline; `restore_account` swaps in a fresh sign-in when it can.
            let saved = if microsoft.status() == ProviderStatus::Ready { saved_account(&data_dir) } else { None };
            app.manage(AppState {
                data_dir,
                settings: Mutex::new(settings),
                fetcher,
                received,
                microsoft,
                account_saved: AtomicBool::new(saved.is_some()),
                account: Mutex::new(saved),
                prepared: Mutex::new(None),
                game: Mutex::new(None),
                stopped: AtomicBool::new(false),
                busy: Mutex::new(()),
                sign_in: Mutex::new(None),
                signed_in: Mutex::new(Err("Sign in first.".into())),
            });
            restore_account(app.handle().clone());
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            overview,
            load_manifest,
            player_skin,
            set_target,
            set_choice,
            install,
            play,
            stop_game,
            open_log,
            open_folder,
            set_memory,
            set_window,
            set_on_play,
            set_jvm_args,
            styles,
            wear_style,
            sign_in_microsoft,
            sign_in_offline,
            sign_out
        ])
        .run(tauri::generate_context!())
        .expect("error while running the launcher");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_failed_request_is_noted() {
        use sbu_launcher_core::fetch::MemoryFetcher;
        let inner = MemoryFetcher::new().with("https://a/x", "ok");
        let watched = Watched { inner: &inner, failed: AtomicBool::new(false) };
        watched.get("https://a/x").unwrap();
        assert!(!watched.failed.load(Ordering::Relaxed));
        assert!(watched.get("https://a/y").is_err());
        assert!(watched.failed.load(Ordering::Relaxed));
    }

    #[test]
    fn dates() {
        assert_eq!(super::civil_from_days(0), (1970, 1, 1));
        assert_eq!(super::civil_from_days(20_436), (2025, 12, 14));
    }

    #[test]
    fn one_unknown_setting_does_not_cost_the_others() {
        let text = r#"{"memoryMb":8192,"onPlay":"hide-in-tray","window":"fullHd","jvmArgs":"-XX:+UseZGC",
            "choices":{"enabled":{"iris":true},"modules":true},"lastSerial":7,"target":"own","fromTheFuture":[1]}"#;
        let s = Settings::read(text.as_bytes()).unwrap();
        assert_eq!((s.memory_mb, s.last_serial, s.jvm_args.as_str()), (8192, 7, "-XX:+UseZGC"));
        assert_eq!((s.window, s.on_play, s.target), (GameWindow::FullHd, OnPlay::Stay, Some(TargetKind::Own)));
        assert!(s.choices.enabled["iris"]);
        let written = serde_json::to_vec(&s).unwrap();
        assert_eq!(Settings::read(&written).unwrap().window, GameWindow::FullHd);
        assert_eq!(Settings::read(b"\xef\xbb\xbf{\"memoryMb\":7}").unwrap().memory_mb, 2048);
    }

    #[test]
    fn an_offline_start_has_a_token_text_and_the_saved_profile_no_secrets() {
        let account = Account {
            kind: AccountKind::Microsoft,
            name: "Player".into(),
            uuid: "u".into(),
            xuid: None,
            access_token: String::new(),
            expires_at: 0,
            refresh_token: Some("SECRET-REFRESH".into()),
            skin_url: None,
        };
        let saved = String::from_utf8(
            serde_json::to_vec(&Account { access_token: "SECRET-MC".into(), ..account.clone() }).unwrap(),
        )
        .unwrap();
        assert!(!saved.contains("SECRET") && saved.contains("Player"), "{saved}");
        assert_eq!(super::offline_ready(account).access_token, "0");
    }

    #[test]
    fn each_channel_has_its_own_rollback_floor() {
        let mut s = Settings::read(br#"{"lastSerial":9}"#).unwrap();
        assert_eq!((s.seen_serial("stable"), s.seen_serial("beta")), (9, 0));
        s.note_serial("beta", 3);
        s.note_serial("stable", 4);
        assert_eq!((s.seen_serial("stable"), s.seen_serial("beta")), (9, 3));
        let again = Settings::read(&serde_json::to_vec(&s).unwrap()).unwrap();
        assert_eq!((again.seen_serial("stable"), again.seen_serial("beta")), (9, 3));
    }

    #[test]
    fn a_damaged_settings_file_is_kept_aside() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("settings.json");
        assert_eq!(Settings::load(&path).channel, "stable");
        std::fs::write(&path, r#"{"memoryMb":8192,"jvmA"#).unwrap();
        assert_eq!(Settings::load(&path).channel, "stable");
        assert!(std::fs::read_to_string(dir.path().join("settings.json.damaged")).unwrap().contains("8192"));
    }
}
