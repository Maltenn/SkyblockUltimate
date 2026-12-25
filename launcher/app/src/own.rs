//! Own mode: our launcher prepares the instance from Mojang's files and starts the game itself.
//! Available with an approved Microsoft sign-in, or with an offline account in development builds.

use std::path::{Path, PathBuf};

use sbu_launcher_core::auth::Account;
use sbu_launcher_core::fetch::Fetcher;
use sbu_launcher_core::files::{self, GameLock};
use sbu_launcher_core::hash::sha1_hex;
use sbu_launcher_core::instance::GameDir;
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

    /// Taken before anything here changes, and kept by the game while it runs.
    pub fn lock(&self) -> PathBuf {
        self.shared.with_file_name("game.lock")
    }
}

/// Everything needed to start the game, once [`prepare`] has run.
pub struct Prepared {
    pub version: VersionFile,
    pub java: PathBuf,
}

/// One of Mojang's or Fabric's lists, kept at `saved`. With a SHA-1 a matching copy needs no network.
/// Without one the server is asked first, and the copy is used when it is down or answers nonsense:
/// a game that is installed starts without them. `offline` (our own list could not be had either) uses
/// a saved copy without asking, so a PC without internet does not wait on every list in turn.
fn json(
    fetcher: &dyn Fetcher,
    url: &str,
    sha1: Option<&str>,
    saved: &Path,
    offline: bool,
) -> Result<(Vec<u8>, Value), String> {
    let read = || {
        let bytes = std::fs::read(saved).ok()?;
        let value = serde_json::from_slice(&bytes).ok()?;
        Some((bytes, value))
    };
    let right = |bytes: &[u8]| sha1.is_none_or(|h| sha1_hex(bytes).eq_ignore_ascii_case(h));
    if (sha1.is_some() || offline)
        && let Some(copy) = read().filter(|(bytes, _)| right(bytes))
    {
        return Ok(copy);
    }
    let fetched = fetcher.get(url).map_err(|e| e.to_string()).and_then(|bytes| {
        let value = serde_json::from_slice(&bytes).ok().filter(|_| right(&bytes));
        let value = value.ok_or_else(|| {
            let name = saved.file_name().unwrap_or_default().to_string_lossy();
            format!("{name} arrived damaged. Try again.")
        })?;
        Ok((bytes, value))
    });
    match fetched {
        Ok((bytes, value)) => {
            save(saved, &bytes)?;
            Ok((bytes, value))
        }
        Err(e) if sha1.is_none() => read().ok_or(e),
        Err(e) => Err(e),
    }
}

fn save(path: &Path, bytes: &[u8]) -> Result<(), String> {
    std::fs::create_dir_all(path.parent().unwrap()).map_err(|e| e.to_string())?;
    sbu_launcher_core::instance::write_atomic(path, bytes).map_err(|e| e.to_string())
}

/// Downloads (or checks) the client, libraries, assets and Java runtime for `minecraft` with
/// Fabric `loader`. `offline`: saved lists are used without asking (see [`json`]). `progress(step, done, total)`.
pub fn prepare(
    paths: &Paths,
    fetcher: &dyn Fetcher,
    minecraft: &str,
    loader: &str,
    offline: bool,
    progress: &(dyn Fn(&str, usize, usize) + Sync),
) -> Result<Prepared, String> {
    prepare_with(paths, fetcher, minecraft, loader, offline, false, progress)
}

/// `old_java`: with the Java that was last whole here, not the one an update that broke off has listed.
fn prepare_with(
    paths: &Paths,
    fetcher: &dyn Fetcher,
    minecraft: &str,
    loader: &str,
    offline: bool,
    old_java: bool,
    progress: &(dyn Fn(&str, usize, usize) + Sync),
) -> Result<Prepared, String> {
    let ctx = RuleContext::current();
    progress("Checking Minecraft", 0, 0);
    let versions = paths.shared.join("versions");
    // A saved list may be older than this version or Java: then the server is asked after all.
    let fresh = |find: &dyn Fn(bool) -> Result<(String, String), String>| {
        find(offline).or_else(|e| if offline { find(false) } else { Err(e) })
    };
    let (url, sha1) = fresh(&|saved| {
        let path = versions.join("version_manifest_v2.json");
        let (_, list) = json(fetcher, mojang::VERSION_MANIFEST, None, &path, saved)?;
        mojang::version_url(&list, minecraft).map_err(|e| e.to_string())
    })?;
    let vanilla_path = versions.join(minecraft).join(format!("{minecraft}.json"));
    let (vanilla_bytes, _) = json(fetcher, &url, Some(&sha1), &vanilla_path, offline)?;
    let vanilla: VersionFile = serde_json::from_slice(&vanilla_bytes).map_err(|e| e.to_string())?;

    let fabric_path = versions.join(format!("fabric-{loader}-{minecraft}.json"));
    let (fabric_bytes, _) =
        json(fetcher, &targets::fabric_profile_url(minecraft, loader), None, &fabric_path, offline)?;
    let fabric: VersionFile = serde_json::from_slice(&fabric_bytes).map_err(|e| e.to_string())?;
    let mut version = launch::merge(&fabric, &vanilla);
    version.inherits_from = Some(minecraft.to_string());

    let mut items = mojang::game_items(&version, &ctx).map_err(|e| e.to_string())?;
    let asset_index = version.asset_index.clone().ok_or("no asset index")?;
    let index_url = asset_index.url.as_deref().ok_or("no asset index URL")?;
    // Several versions share one index name with other contents, so each keeps its own beside its version file.
    let own_index = versions.join(minecraft).join("assets.json");
    let (index_bytes, index) = json(fetcher, index_url, asset_index.sha1.as_deref(), &own_index, offline)?;
    let index_path = paths.shared.join(format!("assets/indexes/{}.json", asset_index.id));
    if std::fs::read(&index_path).ok().as_ref() != Some(&index_bytes) {
        save(&index_path, &index_bytes)?;
    }
    items.extend(mojang::asset_items(&index).map_err(|e| e.to_string())?);
    mojang::download_all(&paths.shared, &items, fetcher, 12, &|d, t| progress("Downloading game", d, t))
        .map_err(|e| e.to_string())?;

    let component = version.java_version.as_ref().map(|j| j.component.clone()).unwrap_or("java-runtime-epsilon".into());
    progress("Checking Java", 0, 0);
    // The list of the Java that was last put in place whole.
    let whole_path = paths.runtimes.join(format!("{component}.whole.json"));
    let whole = std::fs::read(&whole_path).ok();
    let old = whole.as_ref().filter(|_| old_java).and_then(|b| Some((b.clone(), serde_json::from_slice(b).ok()?)));
    let (runtime_bytes, runtime) = match old {
        Some(old) => old,
        None => {
            let platform = mojang::java_platform(ctx.os, &ctx.arch);
            let (murl, msha) = fresh(&|saved| {
                let (_, all) = json(fetcher, mojang::JAVA_RUNTIMES, None, &paths.runtimes.join("all.json"), saved)?;
                mojang::java_manifest_url(&all, platform, &component).map_err(|e| e.to_string())
            })?;
            json(fetcher, &murl, Some(&msha), &paths.runtimes.join(format!("{component}.json")), offline)?
        }
    };
    let runtime_dir = paths.runtimes.join(&component);
    let java_items = mojang::java_items(&runtime).map_err(|e| e.to_string())?;
    mojang::download_all(&runtime_dir, &java_items, fetcher, 12, &|d, t| progress("Downloading Java", d, t))
        .map_err(|e| e.to_string())?;
    if whole.as_ref() != Some(&runtime_bytes) {
        let _ = save(&whole_path, &runtime_bytes); // best effort: only an update that breaks off needs it
    }
    Ok(Prepared { version, java: mojang::java_binary(&runtime_dir, ctx.os) })
}

/// The game with the mods that are already there, for when an update did not arrive: the server of one new
/// jar is down, the network went away halfway, or the new list is no good. Saved lists do. `None` when there is
/// no whole set.
pub fn prepare_installed(
    paths: &Paths,
    fetcher: &dyn Fetcher,
    progress: &(dyn Fn(&str, usize, usize) + Sync),
) -> Option<Prepared> {
    let set = GameDir::new(&paths.game_dir).complete()?;
    prepare_with(paths, fetcher, &set.minecraft, &set.fabric_loader, true, true, progress).ok()
}

/// How the player wants the game started (Settings sheet).
pub struct Options<'a> {
    pub max_memory_mb: u32,
    pub extra_jvm: &'a [String],
    pub resolution: Option<(u32, u32)>,
    pub fullscreen: bool,
}

/// Starts the game, which keeps `lock` until it ends. The command (token removed) and the game's output
/// go to `logs/game.log`.
pub fn start(
    paths: &Paths,
    prepared: &Prepared,
    account: &Account,
    options: &Options,
    launcher_version: &str,
    lock: GameLock,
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
    let mut log = std::fs::File::create(&log_path).map_err(|e| files::explain(&log_path, &e))?;
    use std::io::Write;
    let _ = writeln!(log, "{}\n", launch::redact(&cmd, account).join(" "));
    let err = log.try_clone().map_err(|e| e.to_string())?;
    let mut command = std::process::Command::new(&cmd[0]);
    command.args(&cmd[1..]).current_dir(&paths.game_dir).stdout(log).stderr(err).stdin(lock.into_stdin());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        command.creation_flags(CREATE_NO_WINDOW);
    }
    command.spawn().map_err(|e| format!("Java didn't start: {e}. Try Repair files in Settings."))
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
    let text = read_text(&newest.1)?;
    Some((newest.1, text))
}

/// A log as text. On Windows Java writes a redirected log in the PC's code page, so a player's name or
/// one chat line with a special character makes it invalid UTF-8; the rest still tells what went wrong.
pub fn read_text(path: &Path) -> Option<String> {
    std::fs::read(path).ok().map(|bytes| String::from_utf8_lossy(&bytes).into_owned())
}

#[cfg(test)]
mod tests {
    use super::*;
    use sbu_launcher_core::fetch::MemoryFetcher;
    use serde_json::json;

    /// Mojang's and Fabric's servers with a very small Minecraft.
    fn servers() -> MemoryFetcher {
        servers_with("26.4", "sound", "java")
    }

    /// The same with another version, or with new contents of the asset index and Java, whose names never change.
    fn servers_with(minecraft: &str, asset: &str, java: &str) -> MemoryFetcher {
        let host = "https://x";
        let ctx = RuleContext::current();
        let (client, asset, java) = (b"client", asset.as_bytes(), java.as_bytes());
        let hash = sha1_hex(asset);
        let index = json!({"objects":{"a":{"hash":hash,"size":asset.len()}}}).to_string();
        let vanilla = json!({"id":minecraft,"mainClass":"M","libraries":[],
            "javaVersion":{"component":"java-runtime-epsilon","majorVersion":25},
            "assetIndex":{"id":"30","url":format!("{host}/index"),"sha1":sha1_hex(index.as_bytes())},
            "downloads":{"client":{"url":format!("{host}/client"),"sha1":sha1_hex(client),"size":client.len()}}})
        .to_string();
        let list = json!({"versions":[
            {"id":minecraft,"url":format!("{host}/{minecraft}"),"sha1":sha1_hex(vanilla.as_bytes())}]});
        let file = |name: &str, executable: bool| {
            json!({"type":"file","executable":executable,
                "downloads":{"raw":{"url":format!("{host}/{name}"),"sha1":sha1_hex(java),"size":java.len()}}})
        };
        let runtime = json!({"files":{"bin/java":file("java", true),"lib/modules":file("modules", false)}}).to_string();
        let all = json!({mojang::java_platform(ctx.os, &ctx.arch):{"java-runtime-epsilon":[
            {"manifest":{"url":format!("{host}/runtime"),"sha1":sha1_hex(runtime.as_bytes())}}]}});
        MemoryFetcher::new()
            .with(mojang::VERSION_MANIFEST, list.to_string())
            .with(&format!("{host}/{minecraft}"), vanilla)
            .with(&targets::fabric_profile_url(minecraft, "0.20.1"), r#"{"id":"fabric","mainClass":"Knot"}"#)
            .with("https://x/index", index)
            .with("https://x/client", client.to_vec())
            .with(&format!("{}/{}/{hash}", mojang::ASSET_HOST, &hash[..2]), asset.to_vec())
            .with(mojang::JAVA_RUNTIMES, all.to_string())
            .with("https://x/runtime", runtime)
            .with("https://x/java", java.to_vec())
            .with("https://x/modules", java.to_vec())
    }

    #[test]
    fn an_installed_game_starts_while_the_servers_are_down() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(&dir.path().join("Jörg Müller"));
        let prepare = |f: &MemoryFetcher| prepare(&paths, f, "26.4", "0.20.1", false, &|_, _, _| {});

        let offline = MemoryFetcher::new();
        assert!(prepare(&offline).is_err(), "the first install needs them");
        assert_eq!(prepare(&servers()).unwrap().version.main_class.as_deref(), Some("Knot"));
        assert_eq!(prepare(&offline).unwrap().version.main_class.as_deref(), Some("Knot"));
        let broken = servers().with(mojang::VERSION_MANIFEST, "<html>maintenance</html>").with_status(
            mojang::JAVA_RUNTIMES,
            500,
            "",
        );
        prepare(&broken).unwrap();

        // A list that got damaged on disk is fetched again.
        let vanilla = paths.shared.join("versions/26.4/26.4.json");
        std::fs::write(&vanilla, "").unwrap();
        assert!(prepare(&offline).is_err());
        prepare(&servers()).unwrap();
        assert!(!std::fs::read(&vanilla).unwrap().is_empty());
    }

    #[test]
    fn a_failed_update_starts_what_is_installed() {
        use sbu_launcher_core::hash::sha512_hex;
        use sbu_launcher_core::manifest::ContentManifest;
        use sbu_launcher_core::modules::{self, NoAccess};
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(dir.path());
        let game = GameDir::new(&paths.game_dir);
        let set = |loader: &str, sodium: &str| {
            let file = |id: &str, kind: &str, version: &str| {
                json!({"id":id,"kind":kind,"version":version,"file":format!("{id}-{version}.jar"),
                    "url":format!("https://x/{id}-{version}.jar"),"size":version.len(),
                    "sha512":sha512_hex(version.as_bytes()),"license":"MIT"})
            };
            let text = json!({"schema":1,"channel":"stable","serial":1,"published":"","minecraft":"26.4",
                "fabricLoader":loader,"java":25,
                "files":[file("skyblockultimate","mod","1.0.0"),file("sodium","performance",sodium)]});
            ContentManifest::parse_unsigned(text.to_string().as_bytes()).unwrap()
        };
        let install = |m: &ContentManifest, f: &MemoryFetcher| -> Result<Prepared, String> {
            let prepared = prepare(&paths, f, &m.minecraft, &m.fabric_loader, false, &|_, _, _| {})?;
            let selection = modules::select(m, &Default::default(), &NoAccess).unwrap();
            let plan = game.plan(&selection, m.serial).map_err(|e| e.to_string())?;
            let managed = game.apply(&plan, f, &mut |_, _| {}).map_err(|e| e.to_string())?;
            game.mark_complete(&m.minecraft, &m.fabric_loader, &managed);
            Ok(prepared)
        };
        let main_class = |f: &MemoryFetcher| prepare_installed(&paths, f, &|_, _, _| {})?.version.main_class;
        let up = || servers().with("https://x/skyblockultimate-1.0.0.jar", "1.0.0").with("https://x/sodium-1.jar", "1");

        assert!(install(&set("0.20.1", "1"), &servers()).is_err(), "no mods, no game");
        assert_eq!(main_class(&up()), None, "nothing whole to start");
        install(&set("0.20.1", "1"), &up()).unwrap();

        // The new list and the new Fabric are here, the new Sodium is not.
        let fabric = targets::fabric_profile_url("26.4", "0.21.0");
        let halfway = up().with(&fabric, r#"{"id":"fabric","mainClass":"NewKnot"}"#).with_status(
            "https://x/sodium-2.jar",
            503,
            "",
        );
        assert!(install(&set("0.21.0", "2"), &halfway).is_err());
        assert_eq!(main_class(&halfway).as_deref(), Some("Knot"), "the old set with its own Fabric");
        assert_eq!(main_class(&MemoryFetcher::new()).as_deref(), Some("Knot"), "also with no network at all");

        // A jar that is gone or damaged: this set would not work either.
        std::fs::write(game.mods().join("sodium-1.jar"), "half").unwrap();
        assert_eq!(main_class(&halfway), None);
        std::fs::write(game.mods().join("sodium-1.jar"), "1").unwrap();
        // The old jar cannot go (held open): two versions of Sodium lie there now.
        std::fs::remove_file(game.mods().join("sodium-1.jar")).unwrap();
        std::fs::create_dir(game.mods().join("sodium-1.jar")).unwrap();
        let new = up().with(&fabric, r#"{"id":"fabric","mainClass":"NewKnot"}"#).with("https://x/sodium-2.jar", "2");
        assert!(install(&set("0.21.0", "2"), &new).is_err());
        assert_eq!(main_class(&new), None);
        std::fs::remove_dir(game.mods().join("sodium-1.jar")).unwrap();
        install(&set("0.21.0", "2"), &new).unwrap();
        assert_eq!(main_class(&MemoryFetcher::new()).as_deref(), Some("NewKnot"));
    }

    #[test]
    fn offline_uses_the_saved_lists_without_asking() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(dir.path());
        prepare(&paths, &servers(), "26.4", "0.20.1", false, &|_, _, _| {}).unwrap();
        let again = servers();
        prepare(&paths, &again, "26.4", "0.20.1", true, &|_, _, _| {}).unwrap();
        assert!(again.requested().is_empty(), "asked {:?}", again.requested());
        // Without a saved copy it still asks.
        std::fs::remove_file(paths.runtimes.join("all.json")).unwrap();
        prepare(&paths, &again, "26.4", "0.20.1", true, &|_, _, _| {}).unwrap();
        assert_eq!(again.requested().len(), 1);
    }

    #[test]
    fn a_new_minecraft_is_looked_up_although_our_own_list_came_from_disk() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(dir.path());
        prepare(&paths, &servers(), "26.4", "0.20.1", false, &|_, _, _| {}).unwrap();
        // Our list for 26.5 was saved when the launcher opened; at Play its server is down, Mojang's is not.
        let new = servers_with("26.5", "sound", "java");
        prepare(&paths, &new, "26.5", "0.20.1", true, &|_, _, _| {}).unwrap();
    }

    #[test]
    fn an_update_cut_off_halfway_leaves_the_old_game_ready() {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(dir.path());
        prepare(&paths, &servers(), "26.4", "0.20.1", false, &|_, _, _| {}).unwrap();
        // A whole set of mods beside it.
        let game = GameDir::new(&paths.game_dir);
        std::fs::create_dir_all(game.root().join(".sbu-launcher")).unwrap();
        std::fs::create_dir_all(game.mods()).unwrap();
        std::fs::write(game.mods().join("a.jar"), "a").unwrap();
        let sha512 = sbu_launcher_core::hash::sha512_hex(b"a");
        let managed = json!({"serial":1,"files":{"a.jar":{"id":"a","version":"1","sha512":sha512}}}).to_string();
        std::fs::write(game.root().join(".sbu-launcher/managed.json"), managed).unwrap();
        game.mark_complete("26.4", "0.20.1", &game.managed().unwrap());

        // Minecraft 26.5 with other assets under the same index name, and a new Java of which one file does not come.
        let halfway = servers_with("26.5", "music", "java 2").with_status("https://x/modules", 503, "");
        // Mojang's list names every version there ever was.
        let versions = |f: &MemoryFetcher| -> Vec<Value> {
            let list: Value = serde_json::from_slice(&f.get(mojang::VERSION_MANIFEST).unwrap()).unwrap();
            list["versions"].as_array().unwrap().clone()
        };
        let both = [versions(&halfway), versions(&servers())].concat();
        let halfway = halfway.with(mojang::VERSION_MANIFEST, json!({"versions":both}).to_string());
        assert!(prepare(&paths, &halfway, "26.5", "0.20.1", false, &|_, _, _| {}).is_err());
        for name in ["bin/java", "lib/modules"] {
            let file = paths.runtimes.join("java-runtime-epsilon").join(name);
            assert_eq!(std::fs::read_to_string(file).unwrap(), "java", "{name}: never two halves of a Java");
        }
        let gone = MemoryFetcher::new();
        let old = prepare_installed(&paths, &gone, &|_, _, _| {}).expect("the old game starts without a network");
        assert_eq!(old.version.inherits_from.as_deref(), Some("26.4"));
        let index = std::fs::read(paths.shared.join("assets/indexes/30.json")).unwrap();
        assert_eq!(Some(sha1_hex(&index)), old.version.asset_index.unwrap().sha1, "Minecraft reads its own index");

        // The update still gets there, and Java is replaced whole.
        prepare(&paths, &servers_with("26.5", "music", "java 2"), "26.5", "0.20.1", false, &|_, _, _| {}).unwrap();
        assert_eq!(std::fs::read(paths.runtimes.join("java-runtime-epsilon/lib/modules")).unwrap(), b"java 2");
    }

    #[test]
    fn a_log_in_the_pcs_code_page_is_still_read() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("game.log");
        std::fs::write(&path, b"[CHAT] \xa7aJ\xf6rg\njava.lang.OutOfMemoryError: heap\n").unwrap();
        assert!(read_text(&path).unwrap().contains("OutOfMemoryError"));
    }
}
