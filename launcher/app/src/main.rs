//! Skyblock Ultimate launcher: a thin Tauri 2 shell over `sbu-launcher-core`.
//! Design: docs/launcher.md. Every rule lives in the core crate; this file wires it to the window.

#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod loopback;
mod own;
mod secrets;

use std::path::PathBuf;

use base64::Engine;
use std::sync::{Arc, Mutex};

use sbu_launcher_core::auth::{
    Account, AccountKind, AccountProvider, MicrosoftAuth, OfflineAuth, ProviderStatus, SecretStore,
};
use sbu_launcher_core::fetch::{FetchError, Fetcher, HttpFetcher, Request};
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
/// Where signed manifests are published: `launcher-<channel>.json` and `.json.sig`.
/// Keychain entry holding the Microsoft refresh token.
const REFRESH_KEY: &str = "microsoft-refresh";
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
    last_serial: u64,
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
            memory_mb: targets::DEFAULT_MAX_MEMORY_MB,
            window: GameWindow::Auto,
            on_play: OnPlay::Stay,
            jvm_args: String::new(),
        }
    }
}

struct AppState {
    data_dir: PathBuf,
    settings: Mutex<Settings>,
    fetcher: Arc<dyn Fetcher>,
    microsoft: MicrosoftAuth,
    account: Mutex<Option<Account>>,
    manifest: Mutex<Option<ContentManifest>>,
    prepared: Mutex<Option<own::Prepared>>,
    /// The game we started in own mode, while it runs.
    game: Mutex<Option<std::process::Child>>,
}

impl AppState {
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
struct AppFetcher(HttpFetcher);

impl Fetcher for AppFetcher {
    fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
        if cfg!(debug_assertions)
            && let Request::Get { url, .. } = request
            && let Some(path) = url.strip_prefix("file:///")
        {
            let path = if cfg!(windows) { path.to_string() } else { format!("/{path}") };
            return std::fs::read(&path).map_err(|e| FetchError::Network { url: url.clone(), message: e.to_string() });
        }
        self.0.send(request)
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
    account: Option<AccountView>,
}

#[derive(Serialize)]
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
        let bytes = match std::fs::read(&path) {
            Ok(bytes) => bytes,
            Err(_) => {
                let bytes = state.fetcher.get(&url).ok()?;
                if std::fs::create_dir_all(path.parent()?).is_ok() {
                    let _ = std::fs::write(&path, &bytes);
                }
                bytes
            }
        };
        bytes
            .starts_with(b"\x89PNG\r\n\x1a\n")
            .then(|| format!("data:image/png;base64,{}", base64::engine::general_purpose::STANDARD.encode(&bytes)))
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
}

fn fetch_manifest(state: &AppState) -> Result<ContentManifest, String> {
    if cfg!(debug_assertions)
        && let Some(path) = std::env::var_os("SBU_DEV_MANIFEST")
    {
        let bytes = std::fs::read(&path).map_err(|e| format!("{}: {e}", PathBuf::from(&path).display()))?;
        return ContentManifest::parse_unsigned(&bytes).map_err(|e| e.to_string());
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
        (s.channel.clone(), s.last_serial)
    };
    let url = format!("{MANIFEST_BASE}{channel}/launcher-{channel}.json");
    let bytes = state.fetcher.get(&url).map_err(|e| e.to_string())?;
    let sig = state.fetcher.get(&format!("{url}.sig")).map_err(|e| e.to_string())?;
    ContentManifest::verify_and_parse(&bytes, &String::from_utf8_lossy(&sig), &keys, last_serial)
        .map_err(|e| e.to_string())
}

#[tauri::command]
async fn load_manifest(app: tauri::AppHandle) -> Result<ManifestView, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        let manifest = fetch_manifest(&state)?;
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
                    enabled: !f.optional || choices.enabled.get(&f.id).copied().unwrap_or(f.default_on),
                })
                .collect(),
        };
        *state.manifest.lock().unwrap() = Some(manifest);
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
    let mb = (mb.clamp(2048, 16384) / 1024) * 1024;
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
}

#[tauri::command]
async fn install(app: tauri::AppHandle) -> Result<InstallReport, String> {
    tauri::async_runtime::spawn_blocking(move || install_blocking(&app)).await.map_err(|e| e.to_string())?
}

fn install_blocking(app: &tauri::AppHandle) -> Result<InstallReport, String> {
    let state = app.state::<AppState>();
    let progress = |step: &str, done: usize, total: usize| {
        let _ = app.emit("install-progress", Progress { step: step.into(), done, total });
    };
    let settings = state.settings.lock().unwrap().clone();
    let target = settings.target.ok_or("Choose where to install first.")?;
    let manifest = match state.manifest.lock().unwrap().clone() {
        Some(m) => m,
        None => fetch_manifest(&state)?,
    };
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
    game.apply(&plan, state.fetcher.as_ref(), &mut |done, total| progress("Downloading", done, total))
        .map_err(|e| e.to_string())?;
    {
        let mut s = state.settings.lock().unwrap();
        s.last_serial = s.last_serial.max(manifest.serial);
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

/// Own mode: install or update, then start the game. Returns the process id; `game-exit` follows
/// when it stops, with what went wrong if it crashed.
#[tauri::command]
async fn play(app: tauri::AppHandle) -> Result<u32, String> {
    tauri::async_runtime::spawn_blocking(move || {
        let state = app.state::<AppState>();
        if state.game.lock().unwrap().is_some() {
            return Err("The game is already running.".to_string());
        }
        let account = state.account.lock().unwrap().clone().ok_or("Sign in first.")?;
        install_blocking(&app)?;
        let paths = own::Paths::new(&state.data_dir);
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
            own::start(&paths, prepared, &account, &options, VERSION)?
        };
        let pid = child.id();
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
                    std::thread::sleep(std::time::Duration::from_secs(4));
                    app.exit(0);
                });
            }
        }
        Ok(pid)
    })
    .await
    .map_err(|e| e.to_string())?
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
    let log = std::fs::read_to_string(paths.logs.join("game.log")).unwrap_or_default();
    let report = own::newest_crash_report(paths, started);
    let mut diagnosis = sbu_launcher_core::crash::diagnose(&log, report.as_ref().map(|r| r.1.as_str()), code);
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
        let start = state.microsoft.begin().map_err(|e| e.to_string())?;
        let listener = loopback::Listener::bind().map_err(|e| e.to_string())?;
        let url = start.browser_url.clone().expect("Microsoft sign-in has a browser page");
        tauri_plugin_opener::open_url(&url, None::<&str>).map_err(|e| e.to_string())?;
        let answer = listener.wait(std::time::Duration::from_secs(300)).map_err(|e| e.to_string())?;
        let account = state.microsoft.finish(&start, &answer.code, &answer.state).map_err(|e| e.to_string())?;
        if let Some(token) = &account.refresh_token {
            // Best effort: without the keychain the player signs in again next start.
            let _ = secrets::Keychain.set(REFRESH_KEY, token);
        }
        let view = AccountView { name: account.name.clone(), kind: account.kind };
        *state.account.lock().unwrap() = Some(account);
        Ok(view)
    })
    .await
    .map_err(|e| e.to_string())?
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
    let was = state.account.lock().unwrap().take();
    if was.is_some_and(|a| a.kind == AccountKind::Microsoft) {
        let _ = secrets::Keychain.delete(REFRESH_KEY);
    }
}

/// Signs back in from the keychain's refresh token, in the background, at start.
fn restore_account(app: tauri::AppHandle) {
    std::thread::spawn(move || {
        let state = app.state::<AppState>();
        if state.microsoft.status() != ProviderStatus::Ready {
            return;
        }
        let Some(token) = secrets::Keychain.get(REFRESH_KEY) else { return };
        let stub = Account {
            kind: AccountKind::Microsoft,
            name: String::new(),
            uuid: String::new(),
            xuid: None,
            access_token: String::new(),
            expires_at: 0,
            refresh_token: Some(token),
            skin_url: None,
        };
        match state.microsoft.refresh(&stub) {
            Ok(account) => {
                if let Some(t) = &account.refresh_token {
                    let _ = secrets::Keychain.set(REFRESH_KEY, t);
                }
                *state.account.lock().unwrap() = Some(account);
                let _ = app.emit("account-changed", ());
            }
            // Network trouble or a server error: keep the token and try again next start.
            Err(sbu_launcher_core::auth::AuthError::Fetch(e))
                if !e.status().is_some_and(|s| (400..500).contains(&s)) => {}
            Err(_) => {
                let _ = secrets::Keychain.delete(REFRESH_KEY);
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
            let settings = std::fs::read(data_dir.join("settings.json"))
                .ok()
                .and_then(|b| serde_json::from_slice(&b).ok())
                .unwrap_or_default();
            let fetcher: Arc<dyn Fetcher> =
                Arc::new(AppFetcher(HttpFetcher::new(&format!("SkyblockUltimateLauncher/{VERSION}"))));
            let microsoft =
                MicrosoftAuth::new(MSA_CLIENT_ID.map(str::to_string), loopback::REDIRECT_URI, fetcher.clone());
            app.manage(AppState {
                data_dir,
                settings: Mutex::new(settings),
                fetcher,
                microsoft,
                account: Mutex::new(None),
                manifest: Mutex::new(None),
                prepared: Mutex::new(None),
                game: Mutex::new(None),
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
    #[test]
    fn dates() {
        assert_eq!(super::civil_from_days(0), (1970, 1, 1));
        assert_eq!(super::civil_from_days(20_436), (2025, 12, 14));
    }
}
