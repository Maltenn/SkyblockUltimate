//! Turns Mojang's version file plus Fabric's profile (which `inheritsFrom` it) into the Java
//! command line, for the own-instance mode (after sign-in approval, issue #80). Also lists the
//! library files the instance needs. Downloading the client jar, libraries, assets and Java runtime
//! follows Mojang's manifests and is tested on Marc's PC (cloud machines cannot reach Mojang).

use std::collections::{BTreeMap, HashSet};
use std::path::{Path, PathBuf};

use serde::Deserialize;
use serde_json::Value;

use crate::auth::{Account, AccountKind};
use crate::targets::Os;

#[derive(Debug, Clone, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct VersionFile {
    pub id: String,
    pub inherits_from: Option<String>,
    pub main_class: Option<String>,
    #[serde(default)]
    pub arguments: Arguments,
    #[serde(default)]
    pub libraries: Vec<Library>,
    pub asset_index: Option<AssetIndex>,
    pub java_version: Option<JavaVersion>,
    #[serde(rename = "type")]
    pub kind: Option<String>,
    pub downloads: Option<BTreeMap<String, Download>>,
}

#[derive(Debug, Clone, Deserialize, Default)]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<Value>,
    #[serde(default)]
    pub jvm: Vec<Value>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct AssetIndex {
    pub id: String,
    pub url: Option<String>,
    pub sha1: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JavaVersion {
    pub component: String,
    pub major_version: u32,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Download {
    pub path: Option<String>,
    pub url: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Library {
    pub name: String,
    /// Maven repository base (Fabric style), when there is no `downloads` block.
    pub url: Option<String>,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    pub downloads: Option<LibraryDownloads>,
    #[serde(default)]
    pub rules: Vec<Value>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct LibraryDownloads {
    pub artifact: Option<Download>,
}

/// Merges a child version (Fabric) onto its parent (Minecraft) the way launchers do: the child's
/// main class wins, arguments are appended, and the child's libraries come first and replace a
/// parent library with the same group and artifact (Fabric ships newer ASM, for example).
pub fn merge(child: &VersionFile, parent: &VersionFile) -> VersionFile {
    let key = |l: &Library| {
        let mut parts = l.name.split(':');
        let group = parts.next().unwrap_or("");
        let artifact = parts.next().unwrap_or("");
        let classifier = parts.nth(1).unwrap_or("");
        format!("{group}:{artifact}:{classifier}")
    };
    let mut seen = HashSet::new();
    let mut libraries = Vec::new();
    for lib in child.libraries.iter().chain(parent.libraries.iter()) {
        if seen.insert(key(lib)) {
            libraries.push(lib.clone());
        }
    }
    VersionFile {
        id: child.id.clone(),
        inherits_from: None,
        main_class: child.main_class.clone().or_else(|| parent.main_class.clone()),
        arguments: Arguments {
            game: parent.arguments.game.iter().chain(&child.arguments.game).cloned().collect(),
            jvm: parent.arguments.jvm.iter().chain(&child.arguments.jvm).cloned().collect(),
        },
        libraries,
        asset_index: child.asset_index.clone().or_else(|| parent.asset_index.clone()),
        java_version: child.java_version.clone().or_else(|| parent.java_version.clone()),
        kind: child.kind.clone().or_else(|| parent.kind.clone()),
        downloads: child.downloads.clone().or_else(|| parent.downloads.clone()),
    }
}

/// What rules are checked against.
#[derive(Debug, Clone)]
pub struct RuleContext {
    pub os: Os,
    /// `x86_64`, `aarch64`, ...
    pub arch: String,
    /// Feature flags (`is_demo_user`, `has_custom_resolution`, `is_quick_play_multiplayer`, ...).
    pub features: BTreeMap<String, bool>,
}

impl RuleContext {
    pub fn current() -> Self {
        RuleContext { os: Os::current(), arch: std::env::consts::ARCH.into(), features: BTreeMap::new() }
    }
}

/// Mojang's rule lists: the last matching rule decides; no rules means allowed.
pub fn rules_allow(rules: &[Value], ctx: &RuleContext) -> bool {
    if rules.is_empty() {
        return true;
    }
    let mut allowed = false;
    for rule in rules {
        let mut matches = true;
        if let Some(os) = rule.get("os") {
            if let Some(name) = os.get("name").and_then(Value::as_str) {
                matches &= name == ctx.os.mojang_name();
            }
            if let Some(arch) = os.get("arch").and_then(Value::as_str) {
                let ours = match ctx.arch.as_str() {
                    "x86_64" => "x86_64",
                    "x86" => "x86",
                    "aarch64" => "arm64",
                    other => other,
                };
                matches &= arch == ours;
            }
        }
        if let Some(features) = rule.get("features").and_then(Value::as_object) {
            for (k, v) in features {
                matches &= ctx.features.get(k).copied().unwrap_or(false) == v.as_bool().unwrap_or(false);
            }
        }
        if matches {
            allowed = rule.get("action").and_then(Value::as_str) == Some("allow");
        }
    }
    allowed
}

/// `group:artifact:version[:classifier]` to its path in a Maven repository.
pub fn maven_path(name: &str) -> Option<String> {
    let mut parts = name.split(':');
    let (group, artifact, version) = (parts.next()?, parts.next()?, parts.next()?);
    let classifier = parts.next().map(|c| format!("-{c}")).unwrap_or_default();
    Some(format!("{}/{artifact}/{version}/{artifact}-{version}{classifier}.jar", group.replace('.', "/")))
}

/// A library file the instance needs: where it goes and where it comes from.
#[derive(Debug, Clone, PartialEq)]
pub struct LibraryFile {
    pub path: String,
    pub url: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

pub fn library_files(version: &VersionFile, ctx: &RuleContext) -> Vec<LibraryFile> {
    version
        .libraries
        .iter()
        .filter(|l| rules_allow(&l.rules, ctx))
        .filter_map(|l| {
            if let Some(a) = l.downloads.as_ref().and_then(|d| d.artifact.as_ref()) {
                let path = a.path.clone().or_else(|| maven_path(&l.name))?;
                return Some(LibraryFile { path, url: a.url.clone(), sha1: a.sha1.clone(), size: a.size });
            }
            let path = maven_path(&l.name)?;
            let base = l.url.clone().unwrap_or_else(|| "https://libraries.minecraft.net/".into());
            let base = if base.ends_with('/') { base } else { format!("{base}/") };
            Some(LibraryFile { url: format!("{base}{path}"), path, sha1: l.sha1.clone(), size: l.size })
        })
        .collect()
}

/// Folders of one own instance.
#[derive(Debug, Clone)]
pub struct Layout {
    pub game_dir: PathBuf,
    /// Shared between instances: `libraries/`, `assets/`, `versions/`.
    pub shared_dir: PathBuf,
    pub natives_dir: PathBuf,
}

pub struct LaunchInput<'a> {
    pub version: &'a VersionFile,
    pub account: &'a Account,
    pub layout: &'a Layout,
    pub ctx: &'a RuleContext,
    pub java: &'a Path,
    pub max_memory_mb: u32,
    pub launcher_version: &'a str,
    /// The player's own JVM arguments (from [`parse_jvm_args`]), placed after `-Xmx` so they win.
    pub extra_jvm: &'a [String],
    /// Game window size in pixels; `None` leaves it to Minecraft.
    pub resolution: Option<(u32, u32)>,
    /// Start in fullscreen.
    pub fullscreen: bool,
}

/// JVM options a player may add. Each must start with `-`; options that would replace the class
/// path, the main class or the launcher's own memory limit are refused. At most 40, 4 KB in all.
pub fn parse_jvm_args(text: &str) -> Result<Vec<String>, String> {
    if text.len() > 4096 {
        return Err("Too long (4 KB at most).".into());
    }
    let args: Vec<String> = text.split_whitespace().map(str::to_string).collect();
    if args.len() > 40 {
        return Err("Too many arguments (40 at most).".into());
    }
    for a in &args {
        if !a.starts_with('-') {
            return Err(format!("\"{a}\" is not a JVM option (they start with -)."));
        }
        let lower = a.to_ascii_lowercase();
        let blocked = ["-cp", "-classpath", "--class-path", "-jar", "--module-path", "-p", "-m", "--module"];
        // Also the `--module-path=x` spelling.
        if blocked.contains(&lower.split('=').next().unwrap_or("")) || lower.starts_with("-djava.class.path") {
            return Err(format!("{a} can't be changed here."));
        }
        if lower.starts_with("-xmx") {
            return Err("Set memory with the Memory slider.".into());
        }
        // Options that load or run other programs when the game starts.
        let runs_code = ["-javaagent:", "-agentpath:", "-agentlib:", "-xx:onoutofmemoryerror", "-xx:onerror", "-xrun"];
        if runs_code.iter().any(|p| lower.starts_with(p)) {
            return Err(format!("{a} can't be used here: it runs another program."));
        }
    }
    Ok(args)
}

#[derive(Debug, thiserror::Error, PartialEq)]
pub enum LaunchError {
    #[error("version {0} has no main class")]
    NoMainClass(String),
    #[error("unknown placeholder ${{{0}}} in a game or JVM argument")]
    UnknownPlaceholder(String),
}

/// The full command: program and arguments. Tokens appear only here, never in a log line; callers
/// that print the command must use [`redact`].
pub fn command(input: &LaunchInput) -> Result<Vec<String>, LaunchError> {
    let v = input.version;
    let sep = if input.ctx.os == Os::Windows { ";" } else { ":" };
    let libs = input.layout.shared_dir.join("libraries");
    let mut classpath: Vec<String> =
        library_files(v, input.ctx).iter().map(|f| libs.join(&f.path).to_string_lossy().into_owned()).collect();
    let client_id = v.inherits_from.clone().unwrap_or_else(|| v.id.clone());
    classpath.push(
        input
            .layout
            .shared_dir
            .join("versions")
            .join(&client_id)
            .join(format!("{client_id}.jar"))
            .to_string_lossy()
            .into_owned(),
    );

    let account = input.account;
    let vars: BTreeMap<&str, String> = BTreeMap::from([
        ("auth_player_name", account.name.clone()),
        ("version_name", v.id.clone()),
        ("game_directory", input.layout.game_dir.to_string_lossy().into_owned()),
        ("assets_root", input.layout.shared_dir.join("assets").to_string_lossy().into_owned()),
        ("assets_index_name", v.asset_index.as_ref().map(|a| a.id.clone()).unwrap_or_default()),
        ("auth_uuid", account.uuid.clone()),
        ("auth_access_token", account.access_token.clone()),
        ("auth_xuid", account.xuid.clone().unwrap_or_else(|| "0".into())),
        ("clientid", String::new()),
        ("user_type", if account.kind == AccountKind::Microsoft { "msa" } else { "legacy" }.into()),
        ("version_type", v.kind.clone().unwrap_or_else(|| "release".into())),
        ("natives_directory", input.layout.natives_dir.to_string_lossy().into_owned()),
        ("launcher_name", "skyblock-ultimate".into()),
        ("launcher_version", input.launcher_version.into()),
        ("classpath", classpath.join(sep)),
        ("classpath_separator", sep.into()),
        ("library_directory", libs.to_string_lossy().into_owned()),
    ]);

    let expand = |args: &[Value], out: &mut Vec<String>| -> Result<(), LaunchError> {
        for arg in args {
            let values: Vec<&str> = match arg {
                Value::String(s) => vec![s],
                Value::Object(o) => {
                    let rules = o.get("rules").and_then(Value::as_array).map(Vec::as_slice).unwrap_or(&[]);
                    if !rules_allow(rules, input.ctx) {
                        continue;
                    }
                    match o.get("value") {
                        Some(Value::String(s)) => vec![s],
                        Some(Value::Array(a)) => a.iter().filter_map(Value::as_str).collect(),
                        _ => vec![],
                    }
                }
                _ => vec![],
            };
            for value in values {
                out.push(substitute(value, &vars)?);
            }
        }
        Ok(())
    };

    let mut cmd = vec![input.java.to_string_lossy().into_owned(), format!("-Xmx{}M", input.max_memory_mb)];
    expand(&v.arguments.jvm, &mut cmd)?;
    cmd.extend(input.extra_jvm.iter().cloned());
    cmd.push(v.main_class.clone().ok_or_else(|| LaunchError::NoMainClass(v.id.clone()))?);
    expand(&v.arguments.game, &mut cmd)?;
    if let Some((w, h)) = input.resolution {
        cmd.extend(["--width".into(), w.to_string(), "--height".into(), h.to_string()]);
    }
    if input.fullscreen {
        cmd.push("--fullscreen".into());
    }
    Ok(cmd)
}

fn substitute(s: &str, vars: &BTreeMap<&str, String>) -> Result<String, LaunchError> {
    let mut out = String::with_capacity(s.len());
    let mut rest = s;
    while let Some(start) = rest.find("${") {
        out.push_str(&rest[..start]);
        let after = &rest[start + 2..];
        let Some(end) = after.find('}') else {
            out.push_str(&rest[start..]);
            return Ok(out);
        };
        let key = &after[..end];
        out.push_str(vars.get(key).ok_or_else(|| LaunchError::UnknownPlaceholder(key.into()))?);
        rest = &after[end + 1..];
    }
    out.push_str(rest);
    Ok(out)
}

/// The command with the access token replaced, for logs and crash reports.
pub fn redact(cmd: &[String], account: &Account) -> Vec<String> {
    cmd.iter()
        .map(|a| {
            if account.access_token.len() > 1 && a.contains(&account.access_token) {
                a.replace(&account.access_token, "<token>")
            } else {
                a.clone()
            }
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn parent() -> VersionFile {
        serde_json::from_str(include_str!("../tests/fixtures/minecraft-sample.json")).unwrap()
    }
    fn child() -> VersionFile {
        serde_json::from_str(include_str!("../tests/fixtures/fabric-sample.json")).unwrap()
    }
    fn ctx(os: Os) -> RuleContext {
        RuleContext { os, arch: "x86_64".into(), features: BTreeMap::new() }
    }
    fn account() -> Account {
        Account {
            kind: AccountKind::Microsoft,
            name: "Player".into(),
            uuid: "0123456789abcdef0123456789abcdef".into(),
            xuid: Some("42".into()),
            access_token: "SECRET-TOKEN".into(),
            expires_at: 0,
            refresh_token: None,
            skin_url: None,
        }
    }

    #[test]
    fn maven_paths() {
        assert_eq!(
            maven_path("net.fabricmc:fabric-loader:0.20.1").unwrap(),
            "net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar"
        );
        assert_eq!(
            maven_path("org.lwjgl:lwjgl:3.3.6:natives-windows").unwrap(),
            "org/lwjgl/lwjgl/3.3.6/lwjgl-3.3.6-natives-windows.jar"
        );
    }

    #[test]
    fn rules() {
        let only_windows = serde_json::json!([{"action":"allow","os":{"name":"windows"}}]);
        let not_mac = serde_json::json!([{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]);
        let rules = |v: &Value| v.as_array().unwrap().clone();
        assert!(rules_allow(&rules(&only_windows), &ctx(Os::Windows)));
        assert!(!rules_allow(&rules(&only_windows), &ctx(Os::Linux)));
        assert!(rules_allow(&rules(&not_mac), &ctx(Os::Linux)));
        assert!(!rules_allow(&rules(&not_mac), &ctx(Os::MacOs)));
    }

    #[test]
    fn merge_prefers_fabric_libraries_and_main_class() {
        let merged = merge(&child(), &parent());
        assert_eq!(merged.main_class.as_deref(), Some("net.fabricmc.loader.impl.launch.knot.KnotClient"));
        let asm: Vec<_> = merged.libraries.iter().filter(|l| l.name.starts_with("org.ow2.asm:asm:")).collect();
        assert_eq!(asm.len(), 1);
        assert_eq!(asm[0].name, "org.ow2.asm:asm:9.10.1");
        assert_eq!(merged.java_version.unwrap().major_version, 25);
    }

    #[test]
    fn command_line_for_windows() {
        let merged = merge(&child(), &parent());
        let layout = Layout {
            game_dir: "G:/sbu/instances/skyblock/minecraft".into(),
            shared_dir: "G:/sbu/shared".into(),
            natives_dir: "G:/sbu/natives".into(),
        };
        let c = ctx(Os::Windows);
        let acc = account();
        let input = LaunchInput {
            version: &merged,
            account: &acc,
            layout: &layout,
            ctx: &c,
            java: Path::new("G:/sbu/java/bin/javaw.exe"),
            max_memory_mb: 4096,
            launcher_version: "0.1.0",
            extra_jvm: &[],
            resolution: None,
            fullscreen: false,
        };
        let cmd = command(&input).unwrap();
        assert_eq!(cmd[1], "-Xmx4096M");
        assert!(!cmd.iter().any(|a| a == "--width" || a == "--fullscreen"));
        assert!(cmd.iter().any(|a| a == "-Dos.name=Windows 10"), "windows-only JVM argument kept");
        assert!(!cmd.iter().any(|a| a == "-XstartOnFirstThread"), "mac-only JVM argument dropped");
        let cp = &cmd[cmd.iter().position(|a| a == "-cp").unwrap() + 1];
        assert!(cp.contains(";") && cp.ends_with("26.4.jar") && cp.contains("fabric-loader-0.20.1.jar"));
        assert!(!cp.contains("natives-linux"));
        let main = cmd.iter().position(|a| a == "net.fabricmc.loader.impl.launch.knot.KnotClient").unwrap();
        assert_eq!(cmd[main + 1..main + 3], ["--username".to_string(), "Player".to_string()]);
        assert!(!cmd.iter().any(|a| a == "--demo"));
        assert!(redact(&cmd, &acc).iter().all(|a| !a.contains("SECRET-TOKEN")));
    }

    #[test]
    fn player_options_and_window() {
        let merged = merge(&child(), &parent());
        let layout = Layout { game_dir: "/g".into(), shared_dir: "/s".into(), natives_dir: "/n".into() };
        let c = ctx(Os::Linux);
        let acc = account();
        let extra = parse_jvm_args("  -XX:+UseZGC\n -Dfoo=bar ").unwrap();
        let input = LaunchInput {
            version: &merged,
            account: &acc,
            layout: &layout,
            ctx: &c,
            java: Path::new("/j/java"),
            max_memory_mb: 6144,
            launcher_version: "0.1.0",
            extra_jvm: &extra,
            resolution: Some((1920, 1080)),
            fullscreen: true,
        };
        let cmd = command(&input).unwrap();
        let main = cmd.iter().position(|a| a == "net.fabricmc.loader.impl.launch.knot.KnotClient").unwrap();
        let zgc = cmd.iter().position(|a| a == "-XX:+UseZGC").unwrap();
        assert!(zgc > 1 && zgc < main, "player JVM options go before the main class");
        assert_eq!(cmd[cmd.len() - 5..], ["--width", "1920", "--height", "1080", "--fullscreen"].map(String::from));
    }

    #[test]
    fn jvm_args_are_checked() {
        assert_eq!(parse_jvm_args("").unwrap(), Vec::<String>::new());
        assert_eq!(parse_jvm_args("-XX:+UseG1GC -Dx=1").unwrap(), ["-XX:+UseG1GC", "-Dx=1"]);
        assert!(parse_jvm_args("UseG1GC").is_err());
        assert!(parse_jvm_args("-cp evil.jar").is_err());
        assert!(parse_jvm_args("-jar x").is_err());
        assert!(parse_jvm_args("--class-path=evil.jar").is_err() && parse_jvm_args("--module-path=x").is_err());
        assert!(parse_jvm_args("-Xmx8G").is_err());
        assert!(parse_jvm_args("-Djava.class.path=x").is_err());
        assert!(parse_jvm_args("-javaagent:evil.jar").is_err());
        assert!(parse_jvm_args("-agentpath:/x.so").is_err());
        assert!(parse_jvm_args("-XX:OnOutOfMemoryError=calc").is_err());
        assert!(parse_jvm_args("-XX:+UseZGC").is_ok());
        assert!(parse_jvm_args(&"-a ".repeat(41)).is_err());
    }

    #[test]
    fn unknown_placeholders_are_errors() {
        let vars = BTreeMap::from([("a", "1".to_string())]);
        assert_eq!(substitute("x${a}y", &vars).unwrap(), "x1y");
        assert_eq!(substitute("${b}", &vars), Err(LaunchError::UnknownPlaceholder("b".into())));
    }
}
