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
    #[error("{} arrived damaged twice ({what}). Try again.", file_name(.path))]
    Mismatch { path: String, what: String },
    #[error("{} couldn't be downloaded. {source}", file_name(.path))]
    Download { path: String, source: FetchError },
    #[error("unexpected answer from Mojang: a file would land outside its folder ({0})")]
    UnsafePath(String),
    #[error(transparent)]
    NoSpace(#[from] files::NoSpace),
    #[error(transparent)]
    Fetch(#[from] FetchError),
}

/// The last part of a relative path: what the player recognises in a message.
fn file_name(path: &str) -> &str {
    path.rsplit('/').next().unwrap_or(path)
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
            return Err(MojangError::UnsafePath(path.clone()));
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
/// (done, total) and may be called from any worker. A file that is new here goes to its place at once, so a first
/// install that breaks off goes on from there. One that takes another's place waits for all the others: an update
/// that breaks off leaves the old files whole, not a Java made of two versions.
pub fn download_all(
    root: &Path,
    items: &[Item],
    fetcher: &dyn Fetcher,
    workers: usize,
    progress: &(dyn Fn(usize, usize) + Sync),
) -> Result<usize, MojangError> {
    for item in items {
        if !files::stays_inside(&item.path) {
            return Err(MojangError::UnsafePath(item.path.clone()));
        }
    }
    let mut seen = std::collections::HashSet::new();
    let todo: Vec<&Item> =
        items.iter().filter(|i| !present(&root.join(&i.path), i) && seen.insert(i.path.as_str())).collect();
    for item in &todo {
        // Left by a launcher that was closed or crashed in the middle of this file.
        let _ = std::fs::remove_file(files::beside(&root.join(&item.path), PART));
    }
    files::room_for(root, todo.iter().filter_map(|i| i.size).sum())?;
    let total = todo.len();
    let next = AtomicUsize::new(0);
    let done = AtomicUsize::new(0);
    let error: Mutex<Option<MojangError>> = Mutex::new(None);
    let waiting: Mutex<Vec<PathBuf>> = Mutex::new(Vec::new());
    std::thread::scope(|s| {
        for _ in 0..workers.clamp(1, 16) {
            s.spawn(|| {
                loop {
                    if error.lock().unwrap().is_some() {
                        return;
                    }
                    let i = next.fetch_add(1, Ordering::SeqCst);
                    let Some(item) = todo.get(i) else { return };
                    if let Err(e) = fetch_one(root, item, fetcher, &waiting) {
                        error.lock().unwrap().get_or_insert(e);
                        return;
                    }
                    progress(done.fetch_add(1, Ordering::SeqCst) + 1, total);
                }
            });
        }
    });
    let mut error = error.into_inner().unwrap();
    for path in waiting.into_inner().unwrap() {
        let tmp = files::beside(&path, PART);
        if error.is_none()
            && let Err(e) = files::replace(&tmp, &path)
        {
            error = Some(MojangError::Io(files::explain(&path, &e)));
        }
        if error.is_some() {
            let _ = std::fs::remove_file(&tmp);
        }
    }
    error.map_or(Ok(total), Err)
}

/// Suffix of a file while it downloads: the whole name plus `.part`, as `java.exe` and `java.dll`
/// are fetched at the same time.
const PART: &str = ".part";

/// What is wrong with a download, or `None` when it is the file the list names.
fn damage(item: &Item, bytes: &[u8]) -> Option<String> {
    if let Some(size) = item.size.filter(|s| *s != bytes.len() as u64) {
        return Some(format!("{} instead of {size} bytes", bytes.len()));
    }
    if item.sha1.as_ref().is_some_and(|h| !Expected::Sha1(h.clone()).matches(bytes)) {
        return Some("wrong SHA-1".into());
    }
    None
}

/// Fetches one file, checks it, and moves it into place whole, or leaves it beside its place in `waiting` when
/// another file is there now. A damaged download is asked for once
/// more (a proxy or a busy mirror may cut one); the network layer already retries broken connections.
fn fetch_one(
    root: &Path,
    item: &Item,
    fetcher: &dyn Fetcher,
    waiting: &Mutex<Vec<PathBuf>>,
) -> Result<(), MojangError> {
    let mut second = false;
    let bytes = loop {
        let bytes =
            fetcher.get(&item.url).map_err(|source| MojangError::Download { path: item.path.clone(), source })?;
        match damage(item, &bytes) {
            None => break bytes,
            Some(_) if !second => second = true,
            Some(what) => return Err(MojangError::Mismatch { path: item.path.clone(), what }),
        }
    };
    let path = root.join(&item.path);
    let io = |e: std::io::Error| MojangError::Io(files::explain(&path, &e));
    std::fs::create_dir_all(path.parent().unwrap()).map_err(io)?;
    let tmp = files::beside(&path, PART);
    let placed = files::write_part(&tmp, &bytes, item.executable).and_then(|()| {
        if path.exists() {
            waiting.lock().unwrap().push(path.clone());
            return Ok(());
        }
        files::replace(&tmp, &path)
    });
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
        let ctx = RuleContext { os: Os::Linux, os_version: None, arch: "x86_64".into(), features: Default::default() };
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

    /// Answers each URL from a queue, the last answer repeating: a file that arrives damaged once.
    /// A body, or the HTTP status of a refusal.
    type Answer<B> = Result<B, u16>;
    struct Queue(Mutex<std::collections::HashMap<String, Vec<Answer<Vec<u8>>>>>, AtomicUsize);

    impl Queue {
        fn new(answers: &[(&str, Vec<Answer<&[u8]>>)]) -> Self {
            let map = answers
                .iter()
                .map(|(url, a)| (url.to_string(), a.iter().map(|r| r.map(<[u8]>::to_vec)).collect()))
                .collect();
            Queue(Mutex::new(map), AtomicUsize::new(0))
        }
    }

    impl Fetcher for Queue {
        fn send(&self, request: &crate::fetch::Request) -> Result<Vec<u8>, FetchError> {
            self.1.fetch_add(1, Ordering::SeqCst);
            let url = request.url().to_string();
            let mut map = self.0.lock().unwrap();
            let answers = map.get_mut(&url).ok_or(FetchError::NotFound { url: url.clone() })?;
            let answer = if answers.len() > 1 { answers.remove(0) } else { answers[0].clone() };
            answer.map_err(|status| FetchError::Status { url, status, body: String::new() })
        }
    }

    fn item_for(path: &str, body: &[u8]) -> Item {
        Item {
            url: format!("https://x/{path}"),
            path: path.into(),
            sha1: Some(sha1_hex(body)),
            size: Some(body.len() as u64),
            executable: false,
        }
    }

    #[test]
    fn a_download_damaged_once_is_asked_again_and_twice_is_an_error_naming_the_file() {
        let dir = tempfile::tempdir().unwrap();
        let good = b"client jar bytes";
        let item = item_for("versions/26.4/26.4.jar", good);
        let cut = Queue::new(&[(&item.url, vec![Ok(&good[..4]), Ok(good)])]);
        assert_eq!(download_all(dir.path(), std::slice::from_ref(&item), &cut, 1, &|_, _| {}).unwrap(), 1);
        assert_eq!(cut.1.load(Ordering::SeqCst), 2);
        assert_eq!(std::fs::read(dir.path().join(&item.path)).unwrap(), good);

        let lib = item_for("libraries/org/x/x-1.jar", b"library");
        let wrong = Queue::new(&[(&lib.url, vec![Ok(b"libr4ry")])]);
        let err = download_all(dir.path(), std::slice::from_ref(&lib), &wrong, 1, &|_, _| {}).unwrap_err();
        assert_eq!(wrong.1.load(Ordering::SeqCst), 2, "asked once more, then given up");
        assert_eq!(err.to_string(), "x-1.jar arrived damaged twice (wrong SHA-1). Try again.");
        let short = Queue::new(&[(&lib.url, vec![Ok(b"lib")])]);
        let err = download_all(dir.path(), std::slice::from_ref(&lib), &short, 1, &|_, _| {}).unwrap_err();
        assert!(err.to_string().contains("(3 instead of 7 bytes)"), "{err}");
        assert!(!dir.path().join("libraries/org/x/x-1.jar").exists(), "nothing damaged is left in place");
        assert!(!dir.path().join("libraries/org/x/x-1.jar.part").exists());

        let busy = Queue::new(&[(&lib.url, vec![Err(503)])]);
        let err = download_all(dir.path(), std::slice::from_ref(&lib), &busy, 1, &|_, _| {}).unwrap_err();
        assert!(matches!(&err, MojangError::Download { path, .. } if path == "libraries/org/x/x-1.jar"));
        assert!(err.to_string().starts_with("x-1.jar couldn't be downloaded. x is busy"), "{err}");
    }

    #[test]
    fn a_second_install_repairs_every_store() {
        let shared = tempfile::tempdir().unwrap();
        let runtime = tempfile::tempdir().unwrap();
        let asset = b"sound";
        let hash = sha1_hex(asset);
        let game = vec![
            item_for("versions/26.4/26.4.jar", b"the client jar"),
            item_for("libraries/com/a/a-1.jar", b"library a"),
            item_for("libraries/com/b/b-1-natives-linux.jar", b"natives b"),
            Item {
                url: format!("{ASSET_HOST}/{}/{hash}", &hash[..2]),
                ..item_for(&format!("assets/objects/{}/{hash}", &hash[..2]), asset)
            },
        ];
        let java = vec![
            Item { executable: true, ..item_for("bin/java", b"java launcher") },
            item_for("lib/modules", b"java modules image"),
        ];
        let mut fetcher = MemoryFetcher::new();
        let bodies: Vec<(Item, &[u8])> = vec![
            (game[0].clone(), b"the client jar"),
            (game[1].clone(), b"library a"),
            (game[2].clone(), b"natives b"),
            (game[3].clone(), asset),
            (java[0].clone(), b"java launcher"),
            (java[1].clone(), b"java modules image"),
        ];
        for (i, body) in &bodies {
            fetcher = fetcher.with(&i.url, body.to_vec());
        }
        assert_eq!(download_all(shared.path(), &game, &fetcher, 4, &|_, _| {}).unwrap(), 4);
        assert_eq!(download_all(runtime.path(), &java, &fetcher, 4, &|_, _| {}).unwrap(), 2);

        // Damage each store a different way: cut off, same size but changed, gone, emptied.
        std::fs::write(shared.path().join(&game[0].path), b"the cli").unwrap();
        std::fs::write(shared.path().join(&game[1].path), b"library A").unwrap();
        std::fs::remove_file(shared.path().join(&game[2].path)).unwrap();
        std::fs::write(shared.path().join(&game[3].path), b"").unwrap();
        std::fs::write(runtime.path().join(&java[0].path), b"java launchex").unwrap();
        std::fs::write(runtime.path().join(&java[1].path), b"java").unwrap();
        // And a half download from a launcher that crashed.
        std::fs::write(files::beside(&shared.path().join(&game[1].path), PART), b"lib").unwrap();

        assert_eq!(download_all(shared.path(), &game, &fetcher, 4, &|_, _| {}).unwrap(), 4);
        assert_eq!(download_all(runtime.path(), &java, &fetcher, 4, &|_, _| {}).unwrap(), 2);
        for (i, body) in &bodies {
            let root =
                if i.path.starts_with("bin") || i.path.starts_with("lib/") { runtime.path() } else { shared.path() };
            assert_eq!(std::fs::read(root.join(&i.path)).unwrap(), *body, "{}", i.path);
        }
        assert!(!files::beside(&shared.path().join(&game[1].path), PART).exists());
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let mode = std::fs::metadata(runtime.path().join("bin/java")).unwrap().permissions().mode();
            assert_eq!(mode & 0o111, 0o111, "the repaired java can still be started");
        }
        assert_eq!(download_all(shared.path(), &game, &fetcher, 4, &|_, _| {}).unwrap(), 0, "and then all is well");
    }

    #[test]
    fn files_are_replaced_only_when_all_are_there() {
        let dir = tempfile::tempdir().unwrap();
        let java = |body: &'static [u8]| [item_for("bin/java", body), item_for("lib/modules", body)];
        let old = java(b"old");
        let server = MemoryFetcher::new().with(&old[0].url, b"old").with(&old[1].url, b"old");
        download_all(dir.path(), &old, &server, 1, &|_, _| {}).unwrap();

        let halfway = MemoryFetcher::new().with(&old[0].url, b"new!");
        assert!(download_all(dir.path(), &java(b"new!"), &halfway, 1, &|_, _| {}).is_err());
        let read = |name: &str| std::fs::read(dir.path().join(name)).unwrap();
        assert_eq!((read("bin/java"), read("lib/modules")), (b"old".to_vec(), b"old".to_vec()));
        assert!(!dir.path().join("bin/java.part").exists());

        let new = halfway.with(&old[1].url, b"new!");
        // The same path listed twice is one file.
        let twice = [java(b"new!"), java(b"new!")].concat();
        assert_eq!(download_all(dir.path(), &twice, &new, 4, &|_, _| {}).unwrap(), 2);
        assert_eq!((read("bin/java"), read("lib/modules")), (b"new!".to_vec(), b"new!".to_vec()));
    }

    #[test]
    fn a_download_that_cannot_fit_is_refused_before_it_starts() {
        let dir = tempfile::tempdir().unwrap();
        let huge = Item { size: Some(u64::MAX / 4), ..item_for("versions/26.4/26.4.jar", b"x") };
        let fetcher = MemoryFetcher::new().with(&huge.url, b"x".to_vec());
        let err = download_all(dir.path(), &[huge], &fetcher, 1, &|_, _| {}).unwrap_err();
        assert!(matches!(err, MojangError::NoSpace(_)), "{err}");
        assert!(fetcher.requested().is_empty());
    }

    #[test]
    fn no_listed_path_may_leave_its_folder() {
        let dir = tempfile::tempdir().unwrap();
        let fetcher = MemoryFetcher::new();
        for bad in [
            "../evil.jar",
            "libraries/../../evil.jar",
            "/etc/evil",
            "C:/Windows/evil.exe",
            "C:evil.exe",
            "\\\\server\\share\\evil.jar",
            "libraries\\..\\..\\evil.jar",
            "versions/../../x/x.jar",
            "",
        ] {
            let item = item_for(bad, b"x");
            let err = download_all(dir.path(), &[item], &fetcher, 1, &|_, _| {}).unwrap_err();
            assert!(matches!(err, MojangError::UnsafePath(_)), "{bad}: {err}");
            let runtime = json!({"files":{bad:{"type":"file","downloads":{"raw":{"url":"https://x"}}}}});
            assert!(matches!(java_items(&runtime), Err(MojangError::UnsafePath(_))), "{bad}");
        }
        assert!(fetcher.requested().is_empty(), "refused before anything is fetched");

        // A version file whose id climbs out still ends at the check.
        let mut v: VersionFile = serde_json::from_str(include_str!("../tests/fixtures/minecraft-sample.json")).unwrap();
        v.id = "../../escape".into();
        v.inherits_from = None;
        v.downloads = Some(
            [(
                "client".to_string(),
                serde_json::from_value(json!({"url":"https://x/c.jar","sha1":"c","size":1})).unwrap(),
            )]
            .into(),
        );
        let ctx = RuleContext { os: Os::Linux, os_version: None, arch: "x86_64".into(), features: Default::default() };
        let items = game_items(&v, &ctx).unwrap();
        assert!(matches!(download_all(dir.path(), &items, &fetcher, 1, &|_, _| {}), Err(MojangError::UnsafePath(_))));
    }
}
