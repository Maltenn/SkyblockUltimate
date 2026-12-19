//! Own mode: our launcher prepares the instance from Mojang's files and starts the game itself.
//! Available with an approved Microsoft sign-in, or with an offline account in development builds.

use std::path::{Path, PathBuf};

use sbu_launcher_core::auth::Account;
use sbu_launcher_core::fetch::Fetcher;
use sbu_launcher_core::hash::sha1_hex;
use sbu_launcher_core::launch::{self, LaunchInput, Layout, RuleContext, VersionFile};
use sbu_launcher_core::mojang;
use sbu_launcher_core::targets;
use serde_json::Value;

pub struct Paths {
    pub shared: PathBuf,
    pub game_dir: PathBuf,
    pub runtimes: PathBuf,
    pub logs: PathBuf,
}

impl Paths {
    pub fn new(data_dir: &Path) -> Self {
        Paths {
            shared: data_dir.join("shared"),
            game_dir: data_dir.join("instances").join("skyblock").join("minecraft"),
            runtimes: data_dir.join("runtimes"),
            logs: data_dir.join("logs"),
        }
    }
}

/// Everything needed to start the game, once [`prepare`] has run.
pub struct Prepared {
    pub version: VersionFile,
    pub java: PathBuf,
}

fn json(fetcher: &dyn Fetcher, url: &str, sha1: Option<&str>) -> Result<(Vec<u8>, Value), String> {
    let bytes = fetcher.get(url).map_err(|e| e.to_string())?;
    if let Some(h) = sha1
        && !sha1_hex(&bytes).eq_ignore_ascii_case(h)
    {
        return Err(format!("{url}: checksum does not match"));
    }
    let value = serde_json::from_slice(&bytes).map_err(|e| format!("{url}: {e}"))?;
    Ok((bytes, value))
}

fn save(path: &Path, bytes: &[u8]) -> Result<(), String> {
    std::fs::create_dir_all(path.parent().unwrap()).map_err(|e| e.to_string())?;
    sbu_launcher_core::instance::write_atomic(path, bytes).map_err(|e| e.to_string())
}

/// Downloads (or checks) the client, libraries, assets and Java runtime for `minecraft` with
/// Fabric `loader`. `progress(step, done, total)`.
pub fn prepare(
    paths: &Paths,
    fetcher: &dyn Fetcher,
    minecraft: &str,
    loader: &str,
    progress: &(dyn Fn(&str, usize, usize) + Sync),
) -> Result<Prepared, String> {
    let ctx = RuleContext::current();
    progress("Checking Minecraft", 0, 0);
    let (_, list) = json(fetcher, mojang::VERSION_MANIFEST, None)?;
    let (url, sha1) = mojang::version_url(&list, minecraft).map_err(|e| e.to_string())?;
    let (vanilla_bytes, _) = json(fetcher, &url, Some(&sha1))?;
    save(&paths.shared.join(format!("versions/{minecraft}/{minecraft}.json")), &vanilla_bytes)?;
    let vanilla: VersionFile = serde_json::from_slice(&vanilla_bytes).map_err(|e| e.to_string())?;

    let (fabric_bytes, _) = json(fetcher, &targets::fabric_profile_url(minecraft, loader), None)?;
    let fabric: VersionFile = serde_json::from_slice(&fabric_bytes).map_err(|e| e.to_string())?;
    save(&paths.shared.join(format!("versions/{0}/{0}.json", fabric.id)), &fabric_bytes)?;
    let mut version = launch::merge(&fabric, &vanilla);
    version.inherits_from = Some(minecraft.to_string());

    let mut items = mojang::game_items(&version, &ctx).map_err(|e| e.to_string())?;
    let asset_index = version.asset_index.clone().ok_or("no asset index")?;
    let (index_bytes, index) =
        json(fetcher, asset_index.url.as_deref().ok_or("no asset index URL")?, asset_index.sha1.as_deref())?;
    save(&paths.shared.join(format!("assets/indexes/{}.json", asset_index.id)), &index_bytes)?;
    items.extend(mojang::asset_items(&index).map_err(|e| e.to_string())?);
    mojang::download_all(&paths.shared, &items, fetcher, 12, &|d, t| progress("Downloading game", d, t))
        .map_err(|e| e.to_string())?;

    let component = version.java_version.as_ref().map(|j| j.component.clone()).unwrap_or("java-runtime-epsilon".into());
    progress("Checking Java", 0, 0);
    let (_, all) = json(fetcher, mojang::JAVA_RUNTIMES, None)?;
    let platform = mojang::java_platform(ctx.os, &ctx.arch);
    let (murl, msha) = mojang::java_manifest_url(&all, platform, &component).map_err(|e| e.to_string())?;
    let (_, runtime) = json(fetcher, &murl, Some(&msha))?;
    let runtime_dir = paths.runtimes.join(&component);
    let java_items = mojang::java_items(&runtime).map_err(|e| e.to_string())?;
    mojang::download_all(&runtime_dir, &java_items, fetcher, 12, &|d, t| progress("Downloading Java", d, t))
        .map_err(|e| e.to_string())?;
    Ok(Prepared { version, java: mojang::java_binary(&runtime_dir, ctx.os) })
}

/// How the player wants the game started (Settings sheet).
pub struct Options<'a> {
    pub max_memory_mb: u32,
    pub extra_jvm: &'a [String],
    pub resolution: Option<(u32, u32)>,
    pub fullscreen: bool,
}

/// Starts the game. The command (token removed) and the game's output go to `logs/game.log`.
pub fn start(
    paths: &Paths,
    prepared: &Prepared,
    account: &Account,
    options: &Options,
    launcher_version: &str,
) -> Result<std::process::Child, String> {
    let ctx = RuleContext::current();
    let layout = Layout {
        game_dir: paths.game_dir.clone(),
        shared_dir: paths.shared.clone(),
        natives_dir: paths.shared.join("natives"),
    };
    std::fs::create_dir_all(&layout.natives_dir).map_err(|e| e.to_string())?;
    std::fs::create_dir_all(&paths.logs).map_err(|e| e.to_string())?;
    let input = LaunchInput {
        version: &prepared.version,
        account,
        layout: &layout,
        ctx: &ctx,
        java: &prepared.java,
        max_memory_mb: options.max_memory_mb,
        launcher_version,
        extra_jvm: options.extra_jvm,
        resolution: options.resolution,
        fullscreen: options.fullscreen,
    };
    let cmd = launch::command(&input).map_err(|e| e.to_string())?;
    let log_path = paths.logs.join("game.log");
    let mut log = std::fs::File::create(&log_path).map_err(|e| e.to_string())?;
    use std::io::Write;
    let _ = writeln!(log, "{}\n", launch::redact(&cmd, account).join(" "));
    let err = log.try_clone().map_err(|e| e.to_string())?;
    let mut command = std::process::Command::new(&cmd[0]);
    command.args(&cmd[1..]).current_dir(&paths.game_dir).stdout(log).stderr(err).stdin(std::process::Stdio::null());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        command.creation_flags(CREATE_NO_WINDOW);
    }
    command.spawn().map_err(|e| format!("could not start Java ({}): {e}", cmd[0]))
}

/// The newest crash report written after `since`, as (path, text).
pub fn newest_crash_report(paths: &Paths, since: std::time::SystemTime) -> Option<(PathBuf, String)> {
    let dir = paths.game_dir.join("crash-reports");
    let newest = std::fs::read_dir(dir)
        .ok()?
        .filter_map(Result::ok)
        .filter_map(|e| Some((e.metadata().ok()?.modified().ok()?, e.path())))
        .filter(|(t, _)| *t >= since)
        .max_by_key(|(t, _)| *t)?;
    let text = std::fs::read_to_string(&newest.1).ok()?;
    Some((newest.1, text))
}
