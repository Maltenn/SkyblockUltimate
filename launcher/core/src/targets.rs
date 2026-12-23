//! Where an instance lives. Until Mojang approves our Microsoft sign-in (issue #80) the launcher
//! runs in **profile mode** (docs/client.md §4.6): it installs a "Skyblock Ultimate" profile into
//! the official Minecraft Launcher or an instance into Prism Launcher, fills its `mods/` folder,
//! and that launcher signs in and starts the game. The own-instance target (our launcher starts the
//! game itself, see [`crate::launch`]) is used once approval exists.

use std::fs;
use std::path::{Path, PathBuf};

use serde_json::{Value, json};

use crate::instance::{InstallError, write_atomic};

pub const PROFILE_KEY: &str = "skyblock-ultimate";
pub const PROFILE_NAME: &str = "Skyblock Ultimate";
pub const PRISM_INSTANCE_DIR: &str = "SkyblockUltimate";
/// SkyBlock with mods wants more than the official launcher's 2 GB default.
pub const DEFAULT_MAX_MEMORY_MB: u32 = 4096;

#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum TargetKind {
    /// Our own instance, started by our launcher (needs approved Microsoft sign-in).
    Own,
    /// A profile in the official Minecraft Launcher.
    Official,
    /// An instance in Prism Launcher.
    Prism,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Os {
    Windows,
    MacOs,
    Linux,
}

impl Os {
    pub fn current() -> Self {
        if cfg!(windows) {
            Os::Windows
        } else if cfg!(target_os = "macos") {
            Os::MacOs
        } else {
            Os::Linux
        }
    }
    /// The name Mojang's version files use in rules.
    pub fn mojang_name(self) -> &'static str {
        match self {
            Os::Windows => "windows",
            Os::MacOs => "osx",
            Os::Linux => "linux",
        }
    }
}

/// The environment the default folders come from. `Env::current()` in the app, fakes in tests.
#[derive(Debug, Clone)]
pub struct Env {
    pub os: Os,
    pub home: Option<PathBuf>,
    /// `%APPDATA%` on Windows.
    pub appdata: Option<PathBuf>,
    /// `$XDG_DATA_HOME` on Linux.
    pub xdg_data: Option<PathBuf>,
}

impl Env {
    pub fn current() -> Self {
        let var = |k: &str| std::env::var_os(k).filter(|v| !v.is_empty()).map(PathBuf::from);
        Env {
            os: Os::current(),
            home: var(if cfg!(windows) { "USERPROFILE" } else { "HOME" }),
            appdata: var("APPDATA"),
            xdg_data: var("XDG_DATA_HOME"),
        }
    }

    /// The official launcher's `.minecraft`.
    pub fn official_dir(&self) -> Option<PathBuf> {
        match self.os {
            Os::Windows => self.appdata.as_ref().map(|a| a.join(".minecraft")),
            Os::MacOs => self.home.as_ref().map(|h| h.join("Library/Application Support/minecraft")),
            Os::Linux => self.home.as_ref().map(|h| h.join(".minecraft")),
        }
    }

    /// Prism Launcher's data folder (a portable install has to be picked by hand).
    pub fn prism_dir(&self) -> Option<PathBuf> {
        match self.os {
            Os::Windows => self.appdata.as_ref().map(|a| a.join("PrismLauncher")),
            Os::MacOs => self.home.as_ref().map(|h| h.join("Library/Application Support/PrismLauncher")),
            Os::Linux => self
                .xdg_data
                .clone()
                .or_else(|| self.home.as_ref().map(|h| h.join(".local/share")))
                .map(|d| d.join("PrismLauncher")),
        }
    }
}

/// What the launcher found on this PC.
#[derive(Debug, Clone, serde::Serialize)]
pub struct Detected {
    pub official: Option<PathBuf>,
    pub prism: Option<PathBuf>,
}

pub fn detect(env: &Env) -> Detected {
    let exists = |p: Option<PathBuf>| p.filter(|p| p.is_dir());
    Detected {
        official: exists(env.official_dir())
            .filter(|d| d.join("launcher_profiles.json").is_file() || d.join("versions").is_dir()),
        prism: exists(env.prism_dir())
            .filter(|d| d.join("instances").is_dir() || d.join("prismlauncher.cfg").is_file()),
    }
}

/// Fabric's profile JSON for a Minecraft and loader version. The launcher fetches it from here
/// (needs `meta.fabricmc.net`; not reachable from the cloud test machines).
pub fn fabric_profile_url(minecraft: &str, loader: &str) -> String {
    format!("https://meta.fabricmc.net/v2/versions/loader/{minecraft}/{loader}/profile/json")
}

fn io(path: &Path) -> impl FnOnce(std::io::Error) -> InstallError + '_ {
    move |source| InstallError::Io { path: path.to_path_buf(), source }
}

/// Installs the Fabric version and our profile into the official launcher, the way Fabric's own
/// installer does: `versions/<id>/<id>.json` plus an empty `<id>.jar`, and an entry in
/// `launcher_profiles.json` (and the Microsoft Store copy when it exists). Every other profile
/// and setting in those files is kept as it was. Returns the version id.
///
/// The profile gets its own game directory (`game_dir`), so our mods never mix with the player's
/// other profiles.
pub fn install_official_profile(
    minecraft_dir: &Path,
    fabric_profile_json: &[u8],
    game_dir: &Path,
    now_iso: &str,
) -> Result<String, InstallError> {
    let profile: Value = serde_json::from_slice(fabric_profile_json)
        .map_err(|e| InstallError::Mismatch { id: "fabric-profile".into(), what: format!("not JSON: {e}") })?;
    let id = profile["id"]
        .as_str()
        .filter(|id| crate::manifest::safe_file_name(&format!("{id}.jar")))
        .ok_or_else(|| InstallError::Mismatch { id: "fabric-profile".into(), what: "missing or unsafe id".into() })?
        .to_string();
    let version_dir = minecraft_dir.join("versions").join(&id);
    fs::create_dir_all(&version_dir).map_err(io(&version_dir))?;
    write_atomic(&version_dir.join(format!("{id}.json")), fabric_profile_json)?;
    let jar = version_dir.join(format!("{id}.jar"));
    if !jar.exists() {
        fs::write(&jar, b"").map_err(io(&jar))?;
    }
    fs::create_dir_all(game_dir).map_err(io(game_dir))?;

    // Read both first: one that cannot be read stops the install before anything is changed.
    let mut found = Vec::new();
    for name in ["launcher_profiles.json", "launcher_profiles_microsoft_store.json"] {
        let path = minecraft_dir.join(name);
        let root = match fs::read(&path) {
            Ok(bytes) => player_profiles(&bytes)
                .ok_or_else(|| InstallError::Unreadable { file: name.into(), program: "Minecraft Launcher".into() })?,
            Err(e) if e.kind() != std::io::ErrorKind::NotFound => return Err(io(&path)(e)),
            Err(_) if name == "launcher_profiles.json" => json!({}),
            Err(_) => continue,
        };
        found.push((path, root));
    }
    for (path, mut root) in found {
        upsert_profile(&mut root, &id, game_dir, now_iso);
        write_atomic(&path, &serde_json::to_vec_pretty(&root).unwrap())?;
    }
    Ok(id)
}

/// The official launcher's profile file. `None` when it is damaged: all the player's profiles are in it, so it
/// is never replaced by a fresh one. An empty file holds nothing to lose.
fn player_profiles(bytes: &[u8]) -> Option<Value> {
    let bytes = bytes.strip_prefix(b"\xef\xbb\xbf").unwrap_or(bytes);
    if bytes.trim_ascii().is_empty() {
        return Some(json!({}));
    }
    let root: Value = serde_json::from_slice(bytes).ok()?;
    let usable = root.is_object() && root.get("profiles").is_none_or(Value::is_object);
    usable.then_some(root)
}

fn upsert_profile(root: &mut Value, version_id: &str, game_dir: &Path, now_iso: &str) {
    let obj = root.as_object_mut().unwrap();
    obj.entry("version").or_insert(json!(3));
    obj.entry("settings").or_insert(json!({}));
    let profiles = obj.entry("profiles").or_insert(json!({}));
    let entry = &mut profiles[PROFILE_KEY];
    if !entry.is_object() {
        *entry = json!({});
    }
    let profile = entry.as_object_mut().unwrap();
    // The player's to change: name, icon, memory, window size, Java. Ours: the rest.
    profile.entry("name").or_insert(json!(PROFILE_NAME));
    profile.entry("icon").or_insert(json!("Grass"));
    profile.entry("created").or_insert(json!(now_iso));
    profile.entry("javaArgs").or_insert(json!(format!("-Xmx{DEFAULT_MAX_MEMORY_MB}M -Xms1024M")));
    profile.insert("type".into(), json!("custom"));
    profile.insert("lastUsed".into(), json!(now_iso));
    profile.insert("lastVersionId".into(), json!(version_id));
    profile.insert("gameDir".into(), json!(game_dir.to_string_lossy()));
}

/// Creates or updates our Prism instance: `instance.cfg` and `mmc-pack.json` (Minecraft,
/// Intermediary and Fabric Loader components; Prism resolves LWJGL and Java itself). Keys the
/// player changed in `instance.cfg` are kept. Returns the game directory (`<instance>/minecraft`).
/// Prism should be closed while this runs, or it may write its own copy back on exit.
pub fn install_prism_instance(prism_dir: &Path, minecraft: &str, loader: &str) -> Result<PathBuf, InstallError> {
    let inst = prism_dir.join("instances").join(PRISM_INSTANCE_DIR);
    let game_dir = inst.join("minecraft");
    fs::create_dir_all(&game_dir).map_err(io(&game_dir))?;

    let cfg_path = inst.join("instance.cfg");
    let existing = match fs::read(&cfg_path) {
        // Not UTF-8 means an old Prism wrote it; guessing would garble the player's paths.
        Ok(bytes) => String::from_utf8(bytes)
            .map_err(|_| InstallError::Unreadable { file: "instance.cfg".into(), program: "Prism Launcher".into() })?,
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => String::new(),
        Err(e) => return Err(io(&cfg_path)(e)),
    };
    let mut lines: Vec<String> = existing.trim_start_matches('\u{feff}').lines().map(str::to_string).collect();
    let start = match lines.iter().position(|l| l.trim() == "[General]") {
        Some(i) => i + 1,
        None => {
            lines.insert(0, "[General]".into());
            1
        }
    };
    let defaults = [
        ("ConfigVersion", "1.2".to_string()),
        ("InstanceType", "OneSix".to_string()),
        ("name", PROFILE_NAME.to_string()),
        ("iconKey", "default".to_string()),
        ("OverrideMemory", "true".to_string()),
        ("MaxMemAlloc", DEFAULT_MAX_MEMORY_MB.to_string()),
        ("MinMemAlloc", "1024".to_string()),
    ];
    for (key, value) in defaults {
        let forced = key == "InstanceType";
        // Only [General] counts; another section may follow it.
        let end = lines[start..].iter().position(|l| l.trim().starts_with('[')).map_or(lines.len(), |i| start + i);
        let found = lines[start..end].iter().position(|l| l.split_once('=').is_some_and(|(k, _)| k.trim() == key));
        match found {
            Some(i) if forced => lines[start + i] = format!("{key}={value}"),
            Some(_) => {}
            None => {
                let blank = lines[start..end].iter().rev().take_while(|l| l.trim().is_empty()).count();
                lines.insert(end - blank, format!("{key}={value}"));
            }
        }
    }
    write_atomic(&cfg_path, (lines.join("\n") + "\n").as_bytes())?;

    let pack_path = inst.join("mmc-pack.json");
    let ours = [
        json!({ "uid": "net.minecraft", "version": minecraft, "important": true }),
        json!({ "uid": "net.fabricmc.intermediary", "version": minecraft, "dependencyOnly": true }),
        json!({ "uid": "net.fabricmc.fabric-loader", "version": loader }),
    ];
    // Components the player added in Prism stay, after ours. LWJGL is Prism's: it adds the right one again.
    let old: Option<Value> = fs::read(&pack_path).ok().and_then(|b| serde_json::from_slice(&b).ok());
    let theirs = old.as_ref().and_then(|p| p["components"].as_array()).into_iter().flatten().filter(|c| {
        c["uid"].as_str().is_some_and(|uid| !uid.starts_with("org.lwjgl") && ours.iter().all(|o| o["uid"] != uid))
    });
    let components: Vec<Value> = ours.iter().chain(theirs).cloned().collect();
    let pack = json!({ "formatVersion": 1, "components": components });
    write_atomic(&pack_path, &serde_json::to_vec_pretty(&pack).unwrap())?;
    Ok(game_dir)
}

#[cfg(test)]
mod tests {
    use super::*;

    const FABRIC: &str = r#"{"id":"fabric-loader-0.20.1-26.4","inheritsFrom":"26.4","type":"release",
        "mainClass":"net.fabricmc.loader.impl.launch.knot.KnotClient","arguments":{"game":[],"jvm":[]},"libraries":[]}"#;

    #[test]
    fn default_folders_per_os() {
        let win =
            Env { os: Os::Windows, home: None, appdata: Some("C:/Users/m/AppData/Roaming".into()), xdg_data: None };
        assert_eq!(win.official_dir().unwrap(), PathBuf::from("C:/Users/m/AppData/Roaming/.minecraft"));
        assert_eq!(win.prism_dir().unwrap(), PathBuf::from("C:/Users/m/AppData/Roaming/PrismLauncher"));
        let linux = Env { os: Os::Linux, home: Some("/home/m".into()), appdata: None, xdg_data: None };
        assert_eq!(linux.prism_dir().unwrap(), PathBuf::from("/home/m/.local/share/PrismLauncher"));
        let mac = Env { os: Os::MacOs, home: Some("/Users/m".into()), appdata: None, xdg_data: None };
        assert_eq!(mac.official_dir().unwrap(), PathBuf::from("/Users/m/Library/Application Support/minecraft"));
    }

    #[test]
    fn official_profile_keeps_other_profiles_and_settings() {
        let dir = tempfile::tempdir().unwrap();
        let mc = dir.path().join(".minecraft");
        fs::create_dir_all(&mc).unwrap();
        fs::write(
            mc.join("launcher_profiles.json"),
            r#"{"profiles":{"abc":{"name":"Vanilla","type":"latest-release"}},"settings":{"locale":"de-de"},"version":3}"#,
        )
        .unwrap();
        let game = dir.path().join("sbu-game");
        let id = install_official_profile(&mc, FABRIC.as_bytes(), &game, "2026-12-14T00:00:00.000Z").unwrap();
        assert_eq!(id, "fabric-loader-0.20.1-26.4");
        assert!(mc.join("versions/fabric-loader-0.20.1-26.4/fabric-loader-0.20.1-26.4.jar").is_file());
        let root: Value = serde_json::from_slice(&fs::read(mc.join("launcher_profiles.json")).unwrap()).unwrap();
        assert_eq!(root["profiles"]["abc"]["name"], "Vanilla");
        assert_eq!(root["settings"]["locale"], "de-de");
        assert_eq!(root["profiles"][PROFILE_KEY]["lastVersionId"], id.as_str());
        assert_eq!(root["profiles"][PROFILE_KEY]["javaArgs"], "-Xmx4096M -Xms1024M");

        // The player changes memory; a second install keeps it and the creation date.
        let mut edited = root.clone();
        edited["profiles"][PROFILE_KEY]["javaArgs"] = json!("-Xmx6G");
        fs::write(mc.join("launcher_profiles.json"), serde_json::to_vec(&edited).unwrap()).unwrap();
        install_official_profile(&mc, FABRIC.as_bytes(), &game, "2026-12-15T00:00:00.000Z").unwrap();
        let root: Value = serde_json::from_slice(&fs::read(mc.join("launcher_profiles.json")).unwrap()).unwrap();
        assert_eq!(root["profiles"][PROFILE_KEY]["javaArgs"], "-Xmx6G");
        assert_eq!(root["profiles"][PROFILE_KEY]["created"], "2026-12-14T00:00:00.000Z");
    }

    #[test]
    fn official_profile_refuses_an_unsafe_id() {
        let dir = tempfile::tempdir().unwrap();
        let bad = FABRIC.replace("fabric-loader-0.20.1-26.4", "../../evil");
        assert!(install_official_profile(dir.path(), bad.as_bytes(), &dir.path().join("g"), "t").is_err());
    }

    #[test]
    fn prism_instance_keeps_player_settings() {
        let dir = tempfile::tempdir().unwrap();
        let inst = dir.path().join("instances").join(PRISM_INSTANCE_DIR);
        fs::create_dir_all(&inst).unwrap();
        fs::write(inst.join("instance.cfg"), "[General]\nMaxMemAlloc=8192\nJoinServerOnLaunch=true\n").unwrap();
        let game = install_prism_instance(dir.path(), "26.4", "0.20.1").unwrap();
        assert!(game.ends_with("SkyblockUltimate/minecraft"));
        let cfg = fs::read_to_string(inst.join("instance.cfg")).unwrap();
        assert!(cfg.contains("MaxMemAlloc=8192") && !cfg.contains("MaxMemAlloc=4096"));
        assert!(cfg.contains("JoinServerOnLaunch=true") && cfg.contains("InstanceType=OneSix"));
        let pack: Value = serde_json::from_slice(&fs::read(inst.join("mmc-pack.json")).unwrap()).unwrap();
        assert_eq!(pack["components"][2]["uid"], "net.fabricmc.fabric-loader");
        assert_eq!(pack["components"][2]["version"], "0.20.1");
    }

    #[test]
    fn a_damaged_profile_file_is_never_replaced() {
        let dir = tempfile::tempdir().unwrap();
        let mc = dir.path().join(".minecraft");
        fs::create_dir_all(&mc).unwrap();
        let file = mc.join("launcher_profiles.json");
        let install = || install_official_profile(&mc, FABRIC.as_bytes(), &dir.path().join("g"), "t");
        for damaged in [r#"{"profiles":{"abc":{"name":"Vani"#, "[]", r#"{"profiles":[]}"#] {
            fs::write(&file, damaged).unwrap();
            assert!(install().unwrap_err().to_string().contains("launcher_profiles.json"));
            assert_eq!(fs::read_to_string(&file).unwrap(), damaged);
        }
        // Notepad's byte order mark is no damage, and an empty file holds nothing.
        fs::write(&file, "\u{feff}{\"profiles\":{\"abc\":{\"name\":\"Vanilla\"}}}").unwrap();
        install().unwrap();
        let root: Value = serde_json::from_slice(&fs::read(&file).unwrap()).unwrap();
        assert_eq!(root["profiles"]["abc"]["name"], "Vanilla");
        fs::write(&file, "").unwrap();
        install().unwrap();
    }

    #[test]
    fn our_profile_keeps_what_the_player_set() {
        let mut root = json!({"profiles":{PROFILE_KEY:{"name":"Mine","resolution":{"width":1280},"javaDir":"C:/j"}}});
        upsert_profile(&mut root, "v2", Path::new("g"), "now");
        let p = &root["profiles"][PROFILE_KEY];
        assert_eq!(
            (&p["name"], &p["resolution"]["width"], &p["javaDir"]),
            (&json!("Mine"), &json!(1280), &json!("C:/j"))
        );
        assert_eq!(p["lastVersionId"], "v2");
    }

    #[test]
    fn prism_sections_and_added_components_survive() {
        let dir = tempfile::tempdir().unwrap();
        let inst = dir.path().join("instances").join(PRISM_INSTANCE_DIR);
        fs::create_dir_all(&inst).unwrap();
        fs::write(inst.join("instance.cfg"), "[General]\r\nname=Mine\r\n\r\n[UI]\r\nname=x\r\n").unwrap();
        fs::write(
            inst.join("mmc-pack.json"),
            r#"{"components":[{"uid":"org.lwjgl3","version":"3.3.3"},{"uid":"net.minecraft","version":"26.3"},
                {"uid":"custom.agent","version":"1"}]}"#,
        )
        .unwrap();
        install_prism_instance(dir.path(), "26.4", "0.20.1").unwrap();
        let cfg = fs::read_to_string(inst.join("instance.cfg")).unwrap();
        let (general, ui) = cfg.split_once("[UI]").unwrap();
        assert!(general.contains("name=Mine") && general.contains("InstanceType=OneSix"), "{cfg}");
        assert_eq!(ui.trim(), "name=x");
        let pack: Value = serde_json::from_slice(&fs::read(inst.join("mmc-pack.json")).unwrap()).unwrap();
        let uids: Vec<_> = pack["components"].as_array().unwrap().iter().map(|c| c["uid"].as_str().unwrap()).collect();
        assert_eq!(uids, ["net.minecraft", "net.fabricmc.intermediary", "net.fabricmc.fabric-loader", "custom.agent"]);
        assert_eq!(pack["components"][0]["version"], "26.4");

        fs::write(inst.join("instance.cfg"), b"name=J\xf6rg\n").unwrap();
        assert!(install_prism_instance(dir.path(), "26.4", "0.20.1").is_err());
        assert_eq!(fs::read(inst.join("instance.cfg")).unwrap(), b"name=J\xf6rg\n");
    }
}
