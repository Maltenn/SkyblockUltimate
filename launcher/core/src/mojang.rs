//! Own mode: what an instance needs from Mojang (client jar, libraries, assets, Java runtime) and a
//! downloader that fetches it in parallel, checks every file and skips what is already there.
//! Cloud test machines cannot reach Mojang, so tests use recorded shapes; Marc's PC runs it for
//! real (docs/launcher.md §9).

use std::path::{Path, PathBuf};
use std::sync::Mutex;
use std::sync::atomic::{AtomicUsize, Ordering};

use serde_json::Value;

use crate::fetch::{FetchError, Fetcher};
use crate::files;
use crate::hash::{Expected, sha1_hex};
use crate::launch::{RuleContext, VersionFile, library_files};
use crate::targets::Os;

pub const VERSION_MANIFEST: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
pub const JAVA_RUNTIMES: &str =
    "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
pub const ASSET_HOST: &str = "https://resources.download.minecraft.net";

/// One file to fetch, relative to a root folder.
#[derive(Debug, Clone, PartialEq)]
pub struct Item {
    pub url: String,
    pub path: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    pub executable: bool,
}

#[derive(Debug, thiserror::Error)]
pub enum MojangError {
    #[error("Minecraft {0} is not in Mojang's version list")]
    UnknownVersion(String),
    #[error("no Java runtime {component} for {platform}")]
    NoRuntime { component: String, platform: String },
    #[error("unexpected answer from Mojang: {0}")]
    Shape(String),
    #[error("{0}")]
    Io(String),
    #[error("{path} arrived damaged. Try again.")]
    Mismatch { path: String },
    #[error(transparent)]
    Fetch(#[from] FetchError),
}

fn shape(what: &str) -> MojangError {
    MojangError::Shape(what.into())
}

/// The version file's URL and SHA-1 from Mojang's version list.
pub fn version_url(manifest: &Value, id: &str) -> Result<(String, String), MojangError> {
    let v = manifest["versions"]
        .as_array()
        .ok_or_else(|| shape("versions"))?
        .iter()
        .find(|v| v["id"] == id)
        .ok_or_else(|| MojangError::UnknownVersion(id.into()))?;
    Ok((v["url"].as_str().ok_or_else(|| shape("url"))?.into(), v["sha1"].as_str().ok_or_else(|| shape("sha1"))?.into()))
}

/// Client jar and libraries, relative to the shared folder (`versions/…`, `libraries/…`).
pub fn game_items(version: &VersionFile, ctx: &RuleContext) -> Result<Vec<Item>, MojangError> {
    let client_id = version.inherits_from.clone().unwrap_or_else(|| version.id.clone());
    let client = version.downloads.as_ref().and_then(|d| d.get("client")).ok_or_else(|| shape("downloads.client"))?;
    let mut items = vec![Item {
        url: client.url.clone(),
        path: format!("versions/{client_id}/{client_id}.jar"),
        sha1: client.sha1.clone(),
        size: client.size,
        executable: false,
    }];
    for lib in library_files(version, ctx) {
        items.push(Item {
            url: lib.url,
            path: format!("libraries/{}", lib.path),
            sha1: lib.sha1,
            size: lib.size,
            executable: false,
        });
    }
    Ok(items)
}

fn is_sha1(s: &str) -> bool {
    s.len() == 40 && s.bytes().all(|b| b.is_ascii_hexdigit())
}

/// Asset objects from an asset index file, relative to the shared folder.
pub fn asset_items(index: &Value) -> Result<Vec<Item>, MojangError> {
    let objects = index["objects"].as_object().ok_or_else(|| shape("objects"))?;
    let mut seen = std::collections::HashSet::new();
    let mut items = Vec::new();
    for o in objects.values() {
        let hash = o["hash"].as_str().filter(|h| is_sha1(h)).ok_or_else(|| shape("object hash"))?;
        if !seen.insert(hash.to_string()) {
            continue;
        }
        let prefix = &hash[..2];
        items.push(Item {
            url: format!("{ASSET_HOST}/{prefix}/{hash}"),
            path: format!("assets/objects/{prefix}/{hash}"),
            sha1: Some(hash.into()),
            size: o["size"].as_u64(),
            executable: false,
        });
    }
    Ok(items)
}

/// Mojang's name for this platform in the Java runtime list.
pub fn java_platform(os: Os, arch: &str) -> &'static str {
    match (os, arch) {
        (Os::Windows, "aarch64") => "windows-arm64",
        (Os::Windows, "x86") => "windows-x86",
        (Os::Windows, _) => "windows-x64",
        (Os::MacOs, "aarch64") => "mac-os-arm64",
        (Os::MacOs, _) => "mac-os",
        (Os::Linux, "x86") => "linux-i386",
        (Os::Linux, _) => "linux",
    }
}

/// The runtime's file-list URL and SHA-1 from the runtime index.
pub fn java_manifest_url(all: &Value, platform: &str, component: &str) -> Result<(String, String), MojangError> {
    let entry = &all[platform][component][0]["manifest"];
    match (entry["url"].as_str(), entry["sha1"].as_str()) {
        (Some(u), Some(s)) => Ok((u.into(), s.into())),
        _ => Err(MojangError::NoRuntime { component: component.into(), platform: platform.into() }),
    }
}

/// Files of a Java runtime, relative to its own folder. Links are skipped (the `bin/java` we start
/// is a real file on every platform Mojang ships).
pub fn java_items(manifest: &Value) -> Result<Vec<Item>, MojangError> {
    let files = manifest["files"].as_object().ok_or_else(|| shape("files"))?;
    let mut items = Vec::new();
    for (path, f) in files {
        if f["type"] != "file" {
            continue;
        }
        if !files::stays_inside(path) {
            return Err(shape("unsafe path in runtime"));
        }
        let raw = &f["downloads"]["raw"];
        items.push(Item {
            url: raw["url"].as_str().ok_or_else(|| shape("raw.url"))?.into(),
            path: path.clone(),
            sha1: raw["sha1"].as_str().map(str::to_string),
            size: raw["size"].as_u64(),
            executable: f["executable"].as_bool().unwrap_or(false),
        });
    }
    Ok(items)
}

/// The Java program to start inside a runtime folder.
pub fn java_binary(runtime_dir: &Path, os: Os) -> PathBuf {
    match os {
        Os::Windows => runtime_dir.join("bin").join("javaw.exe"),
        Os::MacOs => runtime_dir.join("jre.bundle/Contents/Home/bin/java"),
        Os::Linux => runtime_dir.join("bin").join("java"),
    }
}

/// Whether the file at `path` is already right (size, then SHA-1).
fn present(path: &Path, item: &Item) -> bool {
    let Ok(meta) = std::fs::metadata(path) else { return false };
    if item.size.is_some_and(|s| s != meta.len()) {
        return false;
    }
    match &item.sha1 {
        Some(h) => std::fs::read(path).map(|b| sha1_hex(&b).eq_ignore_ascii_case(h)).unwrap_or(false),
        None => true,
    }
}

/// Fetches every missing or wrong file under `root` with `workers` threads. `progress` gets
/// (done, total) and may be called from any worker.
pub fn download_all(
    root: &Path,
    items: &[Item],
    fetcher: &dyn Fetcher,
    workers: usize,
    progress: &(dyn Fn(usize, usize) + Sync),
) -> Result<usize, MojangError> {
    for item in items {
        if !files::stays_inside(&item.path) {
            return Err(shape("unsafe path"));
        }
    }
    let todo: Vec<&Item> = items.iter().filter(|i| !present(&root.join(&i.path), i)).collect();
    let total = todo.len();
    let next = AtomicUsize::new(0);
    let done = AtomicUsize::new(0);
    let error: Mutex<Option<MojangError>> = Mutex::new(None);
    std::thread::scope(|s| {
        for _ in 0..workers.clamp(1, 16) {
            s.spawn(|| {
                loop {
                    if error.lock().unwrap().is_some() {
                        return;
                    }
                    let i = next.fetch_add(1, Ordering::SeqCst);
                    let Some(item) = todo.get(i) else { return };
                    if let Err(e) = fetch_one(root, item, fetcher) {
                        error.lock().unwrap().get_or_insert(e);
                        return;
                    }
                    progress(done.fetch_add(1, Ordering::SeqCst) + 1, total);
                }
            });
        }
    });
    match error.into_inner().unwrap() {
        Some(e) => Err(e),
        None => Ok(total),
    }
}

fn fetch_one(root: &Path, item: &Item, fetcher: &dyn Fetcher) -> Result<(), MojangError> {
    let bytes = fetcher.get(&item.url)?;
    if item.size.is_some_and(|s| s != bytes.len() as u64)
        || item.sha1.as_ref().is_some_and(|h| !Expected::Sha1(h.clone()).matches(&bytes))
    {
        return Err(MojangError::Mismatch { path: item.path.clone() });
    }
    let path = root.join(&item.path);
    let io = |e: std::io::Error| MojangError::Io(files::explain(&path, &e));
    std::fs::create_dir_all(path.parent().unwrap()).map_err(io)?;
    // The whole name plus `.part`: `java.exe` and `java.dll` are fetched at the same time.
    let tmp = files::beside(&path, ".part");
    let placed = (|| {
        std::fs::write(&tmp, &bytes)?;
        #[cfg(unix)]
        if item.executable {
            use std::os::unix::fs::PermissionsExt;
            std::fs::set_permissions(&tmp, std::fs::Permissions::from_mode(0o755))?;
        }
        files::replace(&tmp, &path)
    })();
    placed.map_err(|e| {
        let _ = std::fs::remove_file(&tmp);
        io(e)
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fetch::MemoryFetcher;
    use serde_json::json;

    #[test]
    fn version_list_and_runtime_index() {
        let list = json!({"versions":[{"id":"26.4","url":"https://piston-meta.mojang.com/v1/packages/a/26.4.json","sha1":"a"}]});
        assert_eq!(version_url(&list, "26.4").unwrap().1, "a");
        assert!(matches!(version_url(&list, "1.8.9"), Err(MojangError::UnknownVersion(_))));
        let all = json!({"windows-x64":{"java-runtime-epsilon":[{"manifest":{"url":"https://x/m.json","sha1":"b"}}]}});
        assert_eq!(
            java_manifest_url(&all, java_platform(Os::Windows, "x86_64"), "java-runtime-epsilon").unwrap().0,
            "https://x/m.json"
        );
        assert!(java_manifest_url(&all, "linux", "java-runtime-epsilon").is_err());
        assert_eq!(java_platform(Os::MacOs, "aarch64"), "mac-os-arm64");
    }

    #[test]
    fn game_and_asset_items() {
        let mut v: VersionFile = serde_json::from_str(include_str!("../tests/fixtures/minecraft-sample.json")).unwrap();
        v.downloads = Some(
            [(
                "client".to_string(),
                serde_json::from_value(json!({"url":"https://x/client.jar","sha1":"c","size":3})).unwrap(),
            )]
            .into(),
        );
        let ctx = RuleContext { os: Os::Linux, arch: "x86_64".into(), features: Default::default() };
        let items = game_items(&v, &ctx).unwrap();
        assert_eq!(items[0].path, "versions/26.4/26.4.jar");
        assert!(items.iter().any(|i| i.path.ends_with("natives-linux.jar")));
        assert!(!items.iter().any(|i| i.path.ends_with("natives-windows.jar")));

        let h = "ab".repeat(20);
        let index = json!({"objects":{"a.ogg":{"hash":h,"size":3},"b.ogg":{"hash":h,"size":3}}});
        let assets = asset_items(&index).unwrap();
        assert_eq!(assets.len(), 1, "duplicate hashes download once");
        assert_eq!(assets[0].url, format!("{ASSET_HOST}/ab/{h}"));
    }

    #[test]
    fn java_items_skip_links_and_refuse_escapes() {
        let m = json!({"files":{
            "bin":{"type":"directory"},
            "bin/java":{"type":"file","executable":true,"downloads":{"raw":{"url":"https://x/java","sha1":"d","size":1}}},
            "lib/link":{"type":"link","target":"../x"}}});
        let items = java_items(&m).unwrap();
        assert_eq!(items.len(), 1);
        assert!(items[0].executable);
        let bad = json!({"files":{"../evil":{"type":"file","downloads":{"raw":{"url":"https://x"}}}}});
        assert!(java_items(&bad).is_err());
    }

    #[test]
    fn downloads_in_parallel_skip_present_files_and_check_hashes() {
        let dir = tempfile::tempdir().unwrap();
        let mut fetcher = MemoryFetcher::new();
        let mut items = Vec::new();
        for n in 0..40 {
            let body = format!("file {n}");
            let url = format!("https://x/{n}");
            fetcher = fetcher.with(&url, body.clone().into_bytes());
            items.push(Item {
                url,
                path: format!("a/{n}.bin"),
                sha1: Some(sha1_hex(body.as_bytes())),
                size: Some(body.len() as u64),
                executable: false,
            });
        }
        let calls = AtomicUsize::new(0);
        let n = download_all(dir.path(), &items, &fetcher, 8, &|_, _| {
            calls.fetch_add(1, Ordering::SeqCst);
        })
        .unwrap();
        assert_eq!((n, calls.load(Ordering::SeqCst)), (40, 40));
        assert_eq!(download_all(dir.path(), &items, &fetcher, 8, &|_, _| {}).unwrap(), 0, "second run fetches nothing");

        items[0].sha1 = Some("0".repeat(40));
        std::fs::remove_file(dir.path().join("a/0.bin")).unwrap();
        assert!(matches!(download_all(dir.path(), &items, &fetcher, 4, &|_, _| {}), Err(MojangError::Mismatch { .. })));
        assert!(
            download_all(dir.path(), &[Item { path: "../x".into(), ..items[1].clone() }], &fetcher, 1, &|_, _| {})
                .is_err()
        );
    }

    /// Hands out bodies only once every worker has asked, so that they write at the same moment.
    struct AllAtOnce(MemoryFetcher, std::sync::Barrier);

    impl Fetcher for AllAtOnce {
        fn send(&self, request: &crate::fetch::Request) -> Result<Vec<u8>, FetchError> {
            let body = self.0.send(request);
            self.1.wait();
            body
        }
    }

    #[test]
    fn files_that_differ_only_in_their_extension_do_not_mix() {
        for _ in 0..20 {
            let dir = tempfile::tempdir().unwrap();
            // The same size, so that hashing takes equally long and the writes meet.
            let bodies: Vec<(String, Vec<u8>)> =
                (0..8u8).map(|n| (format!("bin/java.x{n}"), vec![n; 50_000])).collect();
            let mut memory = MemoryFetcher::new();
            let mut items = Vec::new();
            for (path, body) in &bodies {
                memory = memory.with(&format!("https://x/{path}"), body.clone());
                items.push(Item {
                    url: format!("https://x/{path}"),
                    path: path.to_string(),
                    sha1: Some(sha1_hex(body)),
                    size: Some(body.len() as u64),
                    executable: true,
                });
            }
            let fetcher = AllAtOnce(memory, std::sync::Barrier::new(8));
            download_all(dir.path(), &items, &fetcher, 8, &|_, _| {}).unwrap();
            for (path, body) in &bodies {
                assert!(std::fs::read(dir.path().join(path)).unwrap() == *body, "{path}");
            }
        }
    }

    #[test]
    fn a_half_installed_runtime_is_completed_and_repaired() {
        let dir = tempfile::tempdir().unwrap();
        let item = |name: &str, body: &str| Item {
            url: format!("https://x/{name}"),
            path: format!("bin/{name}"),
            sha1: Some(sha1_hex(body.as_bytes())),
            size: Some(body.len() as u64),
            executable: false,
        };
        let items = [item("a", "aaaa"), item("b", "bbbb"), item("c", "cccc")];
        std::fs::create_dir_all(dir.path().join("bin")).unwrap();
        std::fs::write(dir.path().join("bin/a"), "aaaa").unwrap();
        std::fs::write(dir.path().join("bin/b"), "bb").unwrap(); // cut off
        std::fs::write(dir.path().join("bin/c"), "\0\0\0\0").unwrap(); // emptied by a power cut
        let fetcher = MemoryFetcher::new().with("https://x/b", "bbbb").with("https://x/c", "cccc");
        assert_eq!(download_all(dir.path(), &items, &fetcher, 3, &|_, _| {}).unwrap(), 2);
        assert_eq!(std::fs::read(dir.path().join("bin/c")).unwrap(), b"cccc");
    }

    #[test]
    fn hashes_and_paths_that_leave_the_folder_are_refused() {
        let index = |hash: &str| json!({"objects":{"a":{"hash":hash,"size":1}}});
        assert!(asset_items(&index("../../../../../../../../../../evil/abcd")).is_err());
        assert!(asset_items(&index("\u{e9}aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")).is_err());
        let runtime = |path: &str| json!({"files":{path:{"type":"file","downloads":{"raw":{"url":"https://x"}}}}});
        assert!(java_items(&runtime("..\\..\\evil.exe")).is_err());
        assert!(java_items(&runtime("C:/Windows/evil.exe")).is_err());
    }
}
