//! Installs a [`Selection`](crate::modules::Selection) into a game directory's `mods/` folder.
//!
//! Rules (docs/launcher.md §4):
//! - The launcher only ever changes files it wrote itself. Which those are is kept in
//!   `<game dir>/.sbu-launcher/managed.json`; a player's own jars are never touched.
//! - A file with our name that we did not write is adopted when its hash matches, otherwise it is
//!   a conflict and left alone (the report says so).
//! - Every download is checked (size and SHA-512) before it is moved into place, and old files are
//!   removed only after every new one is in place, so a failed update leaves the old set working.
//! - Updates run before the game starts, never while it runs.

use std::collections::BTreeMap;
use std::fs;
use std::io;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::fetch::{FetchError, Fetcher, Request};
use crate::files;
use crate::hash::sha512_hex;
use crate::manifest::safe_file_name;
use crate::modules::{Selected, Selection};

const STATE_DIR: &str = ".sbu-launcher";
const STATE_FILE: &str = "managed.json";
/// The same list again, for when the first one is damaged: without it we would no longer know which
/// jars are ours, and old ones would stay beside the new.
const STATE_COPY: &str = "managed.json.bak";

/// The last set that was put in place completely, and the game it is for.
const COMPLETE_FILE: &str = "complete.json";

/// A whole set of ours in `mods/`: what the game can start with when an update did not arrive.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct Complete {
    pub minecraft: String,
    pub fabric_loader: String,
    files: BTreeMap<String, ManagedFile>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize, PartialEq)]
pub struct Managed {
    /// Manifest serial last applied here (rollback protection is per install).
    pub serial: u64,
    /// File name in `mods/` to what we wrote there.
    pub files: BTreeMap<String, ManagedFile>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct ManagedFile {
    pub id: String,
    pub version: String,
    pub sha512: String,
}

#[derive(Debug, Clone, PartialEq)]
pub enum Action {
    Keep { file: String },
    Adopt { selected: Selected },
    Download { selected: Selected },
    Remove { file: String },
    Conflict { file: String, id: String },
}

#[derive(Debug, Default)]
pub struct Plan {
    pub actions: Vec<Action>,
    pub serial: u64,
}

impl Plan {
    pub fn downloads(&self) -> usize {
        self.actions.iter().filter(|a| matches!(a, Action::Download { .. })).count()
    }
    pub fn is_noop(&self) -> bool {
        self.actions.iter().all(|a| matches!(a, Action::Keep { .. }))
    }
}

#[derive(Debug, thiserror::Error)]
pub enum InstallError {
    #[error("{}", files::explain(.path, .source))]
    Io { path: PathBuf, source: io::Error },
    #[error("{file} can't be read, so it was left alone. Open the {program} once, close it and try again.")]
    Unreadable { file: String, program: String },
    #[error("{id}: {source}")]
    Fetch { id: String, source: FetchError },
    #[error("{id}: the download arrived damaged twice ({what}). Nothing was changed; try again.")]
    Mismatch { id: String, what: String },
    #[error("{id}: the file name {file:?} is not allowed in mods/. Nothing was changed.")]
    UnsafeName { id: String, file: String },
    #[error(transparent)]
    NoSpace(#[from] files::NoSpace),
}

fn io_err(path: &Path) -> impl FnOnce(io::Error) -> InstallError + '_ {
    move |source| InstallError::Io { path: path.to_path_buf(), source }
}

/// A game directory (`.minecraft` or an instance's `minecraft`).
pub struct GameDir {
    root: PathBuf,
}

impl GameDir {
    pub fn new(root: impl Into<PathBuf>) -> Self {
        Self { root: root.into() }
    }
    pub fn root(&self) -> &Path {
        &self.root
    }
    pub fn mods(&self) -> PathBuf {
        self.root.join("mods")
    }
    fn state_path(&self) -> PathBuf {
        self.root.join(STATE_DIR).join(STATE_FILE)
    }

    pub fn managed(&self) -> Result<Managed, InstallError> {
        for path in [self.state_path(), self.root.join(STATE_DIR).join(STATE_COPY)] {
            match fs::read(&path) {
                Ok(bytes) => {
                    if let Ok(mut managed) = serde_json::from_slice::<Managed>(&bytes) {
                        // These names are deleted later; nothing outside `mods/` may be among them.
                        managed.files.retain(|name, _| safe_file_name(name));
                        return Ok(managed);
                    }
                }
                Err(e) if e.kind() == io::ErrorKind::NotFound => {}
                Err(e) => return Err(io_err(&path)(e)),
            }
        }
        Ok(Managed::default())
    }

    fn save_managed(&self, managed: &Managed) -> Result<(), InstallError> {
        let path = self.state_path();
        let dir = path.parent().unwrap();
        fs::create_dir_all(dir).map_err(io_err(dir))?;
        let bytes = serde_json::to_vec_pretty(managed).unwrap();
        write_atomic(&path, &bytes)?;
        write_atomic(&dir.join(STATE_COPY), &bytes)
    }

    /// Notes that `managed`, just applied without an error, is a whole set for this game. Best effort:
    /// without the note a later update that fails keeps the game from starting.
    pub fn mark_complete(&self, minecraft: &str, fabric_loader: &str, managed: &Managed) {
        let complete =
            Complete { minecraft: minecraft.into(), fabric_loader: fabric_loader.into(), files: managed.files.clone() };
        let path = self.root.join(STATE_DIR).join(COMPLETE_FILE);
        let bytes = serde_json::to_vec_pretty(&complete).unwrap();
        if fs::read(&path).ok().as_deref() != Some(&bytes) {
            let _ = files::write_atomic(&path, &bytes);
        }
    }

    /// The set noted last, if it is still what lies in `mods/`: every jar unchanged, and none of ours
    /// from another set beside it.
    pub fn complete(&self) -> Option<Complete> {
        let bytes = fs::read(self.root.join(STATE_DIR).join(COMPLETE_FILE)).ok()?;
        let complete: Complete = serde_json::from_slice(&bytes).ok()?;
        let whole = !complete.files.is_empty()
            && self.managed().ok()?.files == complete.files
            && complete.files.iter().all(|(name, f)| {
                fs::read(self.mods().join(name)).is_ok_and(|jar| sha512_hex(&jar).eq_ignore_ascii_case(&f.sha512))
            });
        whole.then_some(complete)
    }

    /// Compares what is on disk with what the selection wants. Reads files, writes nothing.
    pub fn plan(&self, selection: &Selection, serial: u64) -> Result<Plan, InstallError> {
        let managed = self.managed()?;
        let mods = self.mods();
        let mut actions = Vec::new();
        for sel in &selection.install {
            let f = &sel.file;
            // The manifest checks this too; a selection built any other way must not reach outside `mods/`.
            if !safe_file_name(&f.file) {
                return Err(InstallError::UnsafeName { id: f.id.clone(), file: f.file.clone() });
            }
            let path = mods.join(&f.file);
            let on_disk = match fs::read(&path) {
                Ok(bytes) => Some(sha512_hex(&bytes)),
                Err(e) if e.kind() == io::ErrorKind::NotFound => None,
                Err(e) => return Err(io_err(&path)(e)),
            };
            let known = managed.files.iter().find(|(name, _)| same_file(name, &f.file));
            let ours = known.is_some();
            let matches = on_disk.as_deref().is_some_and(|h| h.eq_ignore_ascii_case(&f.sha512));
            actions.push(match (on_disk.is_some(), ours, matches) {
                (true, true, true) => {
                    if known.is_some_and(|(name, k)| *name == f.file && k.sha512.eq_ignore_ascii_case(&f.sha512)) {
                        Action::Keep { file: f.file.clone() }
                    } else {
                        Action::Adopt { selected: sel.clone() }
                    }
                }
                (true, false, true) => Action::Adopt { selected: sel.clone() },
                (true, false, false) => Action::Conflict { file: f.file.clone(), id: f.id.clone() },
                _ => Action::Download { selected: sel.clone() },
            });
        }
        for file in managed.files.keys() {
            if !selection.install.iter().any(|s| same_file(&s.file.file, file)) {
                actions.push(Action::Remove { file: file.clone() });
            }
        }
        Ok(Plan { actions, serial })
    }

    /// Carries out a plan. `progress` gets (done, total) downloads.
    pub fn apply(
        &self,
        plan: &Plan,
        fetcher: &dyn Fetcher,
        progress: &mut dyn FnMut(usize, usize),
    ) -> Result<Managed, InstallError> {
        let mods = self.mods();
        fs::create_dir_all(&mods).map_err(io_err(&mods))?;
        for entry in fs::read_dir(&mods).map_err(io_err(&mods))?.filter_map(Result::ok) {
            // Left by a launcher that was closed in the middle of a download.
            if entry.file_name().to_str().is_some_and(|n| n.starts_with('.') && n.ends_with(".jar.part")) {
                let _ = fs::remove_file(entry.path());
            }
        }
        let before = self.managed()?;
        let total = plan.downloads();
        let need = plan
            .actions
            .iter()
            .filter_map(|a| match a {
                Action::Download { selected } => Some(selected.file.size),
                _ => None,
            })
            .sum();
        files::room_for(&mods, need)?;
        let mut done = 0;

        // 1. Download and verify everything into hidden temporary files (Fabric ignores them).
        let mut staged = Staged::default();
        for action in &plan.actions {
            if let Action::Download { selected } = action {
                let f = &selected.file;
                if !safe_file_name(&f.file) {
                    return Err(InstallError::UnsafeName { id: f.id.clone(), file: f.file.clone() });
                }
                let request = Request::Get { url: f.url.clone(), bearer: selected.bearer.clone() };
                // A damaged download is asked for once more: a proxy or a busy mirror may cut one.
                let mut second = false;
                let bytes = loop {
                    let bytes =
                        fetcher.send(&request).map_err(|source| InstallError::Fetch { id: f.id.clone(), source })?;
                    let damage = if bytes.len() as u64 != f.size {
                        Some(format!("{} instead of {} bytes", bytes.len(), f.size))
                    } else if !f.expected().matches(&bytes) {
                        Some("wrong SHA-512".into())
                    } else {
                        None
                    };
                    match damage {
                        None => break bytes,
                        Some(_) if !second => second = true,
                        Some(what) => return Err(InstallError::Mismatch { id: f.id.clone(), what }),
                    }
                };
                let tmp = mods.join(format!(".{}.part", f.file));
                staged.0.push((tmp.clone(), mods.join(&f.file)));
                files::write_part(&tmp, &bytes, false).map_err(io_err(&tmp))?;
                done += 1;
                progress(done, total);
            }
        }

        // 2. Write down what becomes ours, then move the new files into place. In this order a
        //    launcher that dies in between never forgets a jar it wrote.
        let mut managed = before.clone();
        for action in &plan.actions {
            if let Action::Download { selected } | Action::Adopt { selected } = action {
                record(&mut managed, selected);
            }
        }
        self.save_managed(&managed)?;
        let mut added = Vec::new();
        for (tmp, dest) in &staged.0 {
            let is_new = !dest.exists();
            if let Err(e) = files::replace(tmp, dest) {
                // Back to the old set: new jars beside their old versions would not start.
                for path in &added {
                    let _ = fs::remove_file(path);
                }
                let _ = self.save_managed(&before);
                return Err(io_err(dest)(e));
            }
            if is_new {
                added.push(dest);
            }
        }
        // 3. Only now remove what the new set no longer has. What cannot go now stays on the list.
        let mut stuck = None;
        for action in &plan.actions {
            if let Action::Remove { file } = action {
                let path = mods.join(file);
                match fs::remove_file(&path) {
                    Err(e) if e.kind() != io::ErrorKind::NotFound => {
                        stuck.get_or_insert(InstallError::Io { path, source: e });
                    }
                    _ => {
                        managed.files.remove(file);
                    }
                }
            }
        }
        if stuck.is_none() {
            managed.serial = managed.serial.max(plan.serial);
        }
        self.save_managed(&managed)?;
        stuck.map_or(Ok(managed), Err)
    }
}

/// Downloads waiting to be moved, as (temporary file, its place). What is still there at the end,
/// whatever went wrong, is removed.
#[derive(Default)]
struct Staged(Vec<(PathBuf, PathBuf)>);

impl Drop for Staged {
    fn drop(&mut self) {
        for (tmp, _) in &self.0 {
            let _ = fs::remove_file(tmp);
        }
    }
}

/// Whether two names are one file here. Windows and macOS do not tell `Sodium.jar` from
/// `sodium.jar`, so a release that only changes the case must not remove what it just wrote.
fn same_file(a: &str, b: &str) -> bool {
    if cfg!(any(windows, target_os = "macos")) { a.eq_ignore_ascii_case(b) } else { a == b }
}

fn record(managed: &mut Managed, selected: &Selected) {
    let f = &selected.file;
    managed.files.retain(|name, _| !same_file(name, &f.file));
    managed.files.insert(
        f.file.clone(),
        ManagedFile { id: f.id.clone(), version: f.version.clone(), sha512: f.sha512.to_ascii_lowercase() },
    );
}

/// [`files::write_atomic`] with the path in the error.
pub fn write_atomic(path: &Path, bytes: &[u8]) -> Result<(), InstallError> {
    files::write_atomic(path, bytes).map_err(io_err(path))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fetch::MemoryFetcher;
    use crate::manifest::{Access, Kind, ManifestFile};

    fn sel(id: &str, version: &str, body: &[u8]) -> Selected {
        Selected {
            file: ManifestFile {
                id: id.into(),
                kind: Kind::Performance,
                version: version.into(),
                file: format!("{id}-{version}.jar"),
                url: format!("https://example.invalid/{id}-{version}.jar"),
                size: body.len() as u64,
                sha512: sha512_hex(body),
                license: "MIT".into(),
                optional: false,
                default_on: true,
                access: Access::Public,
                requires: Default::default(),
                needs: Default::default(),
            },
            bearer: None,
        }
    }

    fn selection(items: Vec<Selected>) -> Selection {
        Selection { install: items, skipped: vec![] }
    }

    #[test]
    fn installs_updates_and_removes_only_its_own_files() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        fs::create_dir_all(game.mods()).unwrap();
        fs::write(game.mods().join("players-own-mod.jar"), b"mine").unwrap();

        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/sodium-1.1.0.jar", b"s2".to_vec())
            .with("https://example.invalid/lithium-1.0.0.jar", b"l1".to_vec());

        let first = selection(vec![sel("sodium", "1.0.0", b"s1"), sel("lithium", "1.0.0", b"l1")]);
        let plan = game.plan(&first, 3).unwrap();
        assert_eq!(plan.downloads(), 2);
        let mut calls = vec![];
        game.apply(&plan, &fetcher, &mut |d, t| calls.push((d, t))).unwrap();
        assert_eq!(calls, [(1, 2), (2, 2)]);
        assert!(game.plan(&first, 3).unwrap().is_noop());

        let second = selection(vec![sel("sodium", "1.1.0", b"s2")]);
        let plan = game.plan(&second, 4).unwrap();
        let managed = game.apply(&plan, &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(managed.serial, 4);
        assert_eq!(managed.files.keys().collect::<Vec<_>>(), ["sodium-1.1.0.jar"]);
        let mut names: Vec<_> =
            fs::read_dir(game.mods()).unwrap().map(|e| e.unwrap().file_name().into_string().unwrap()).collect();
        names.sort();
        assert_eq!(names, ["players-own-mod.jar", "sodium-1.1.0.jar"]);
    }

    #[test]
    fn a_bad_download_changes_nothing() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let good = MemoryFetcher::new().with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &good, &mut |_, _| {}).unwrap();

        let evil = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.1.0.jar", b"evil".to_vec())
            .with("https://example.invalid/lithium-1.0.0.jar", b"l1".to_vec());
        let next = selection(vec![sel("lithium", "1.0.0", b"l1"), sel("sodium", "1.1.0", b"s2")]);
        let err = game.apply(&game.plan(&next, 2).unwrap(), &evil, &mut |_, _| {}).unwrap_err();
        assert!(matches!(err, InstallError::Mismatch { .. }), "{err}");
        let names: Vec<_> =
            fs::read_dir(game.mods()).unwrap().map(|e| e.unwrap().file_name().into_string().unwrap()).collect();
        assert_eq!(names, ["sodium-1.0.0.jar"]);
        assert_eq!(game.managed().unwrap().serial, 1);
    }

    #[test]
    fn foreign_file_with_our_name_is_adopted_or_left_alone() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        fs::create_dir_all(game.mods()).unwrap();
        fs::write(game.mods().join("sodium-1.0.0.jar"), b"s1").unwrap();
        fs::write(game.mods().join("lithium-1.0.0.jar"), b"patched by someone").unwrap();
        let s = selection(vec![sel("sodium", "1.0.0", b"s1"), sel("lithium", "1.0.0", b"l1")]);
        let plan = game.plan(&s, 1).unwrap();
        assert!(matches!(plan.actions[0], Action::Adopt { .. }));
        assert_eq!(plan.actions[1], Action::Conflict { file: "lithium-1.0.0.jar".into(), id: "lithium".into() });
        game.apply(&plan, &MemoryFetcher::new(), &mut |_, _| {}).unwrap();
        assert_eq!(fs::read(game.mods().join("lithium-1.0.0.jar")).unwrap(), b"patched by someone");
        assert!(game.managed().unwrap().files.contains_key("sodium-1.0.0.jar"));
    }

    #[test]
    fn module_downloads_carry_the_token() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let mut m = sel("sbu-cosmetics", "0.1.0", b"c");
        m.bearer = Some("session".into());
        let fetcher = MemoryFetcher::new().with("https://example.invalid/sbu-cosmetics-0.1.0.jar", b"c".to_vec());
        game.apply(&game.plan(&selection(vec![m]), 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(
            fetcher.requested()[0],
            Request::Get {
                url: "https://example.invalid/sbu-cosmetics-0.1.0.jar".into(),
                bearer: Some("session".into())
            }
        );
    }

    fn names(game: &GameDir) -> Vec<String> {
        let mut names: Vec<_> =
            fs::read_dir(game.mods()).unwrap().map(|e| e.unwrap().file_name().into_string().unwrap()).collect();
        names.sort();
        names
    }

    #[test]
    fn a_damaged_list_does_not_leave_old_jars_beside_the_new() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/sodium-1.1.0.jar", b"s2".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        for damage in [&b""[..], b"\0\0\0\0", b"{\"serial\":"] {
            fs::write(game.state_path(), damage).unwrap();
            assert_eq!(game.managed().unwrap().serial, 1);
        }
        let second = selection(vec![sel("sodium", "1.1.0", b"s2")]);
        game.apply(&game.plan(&second, 2).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(names(&game), ["sodium-1.1.0.jar"]);
    }

    #[test]
    fn the_list_cannot_name_files_outside_mods() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path().join("game"));
        fs::create_dir_all(game.root().join(STATE_DIR)).unwrap();
        fs::write(dir.path().join("diary.txt"), b"mine").unwrap();
        fs::write(
            game.state_path(),
            r#"{"serial":1,"files":{"../../diary.txt":{"id":"x","version":"1","sha512":"0"}}}"#,
        )
        .unwrap();
        game.apply(&game.plan(&selection(vec![]), 2).unwrap(), &MemoryFetcher::new(), &mut |_, _| {}).unwrap();
        assert!(dir.path().join("diary.txt").is_file());
    }

    #[test]
    fn a_move_that_fails_puts_the_old_set_back() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/sodium-1.1.0.jar", b"s2".to_vec())
            .with("https://example.invalid/lithium-1.0.0.jar", b"l1".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();

        let next = selection(vec![sel("sodium", "1.1.0", b"s2"), sel("lithium", "1.0.0", b"l1")]);
        let plan = game.plan(&next, 2).unwrap();
        // Something that cannot be replaced sits in lithium's place.
        fs::create_dir_all(game.mods().join("lithium-1.0.0.jar").join("x")).unwrap();
        assert!(game.apply(&plan, &fetcher, &mut |_, _| {}).is_err());
        assert_eq!(names(&game), ["lithium-1.0.0.jar", "sodium-1.0.0.jar"], "no second Sodium, no .part files");
        let managed = game.managed().unwrap();
        assert_eq!((managed.serial, managed.files.len()), (1, 1));
    }

    #[test]
    fn a_jar_that_cannot_be_removed_stays_ours() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/sodium-1.1.0.jar", b"s2".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        let next = selection(vec![sel("sodium", "1.1.0", b"s2")]);
        let plan = game.plan(&next, 2).unwrap();
        // A folder cannot be removed as a file, like a jar the running game holds on Windows.
        fs::remove_file(game.mods().join("sodium-1.0.0.jar")).unwrap();
        fs::create_dir(game.mods().join("sodium-1.0.0.jar")).unwrap();
        assert!(game.apply(&plan, &fetcher, &mut |_, _| {}).is_err());
        let managed = game.managed().unwrap();
        assert_eq!(managed.files.keys().collect::<Vec<_>>(), ["sodium-1.0.0.jar", "sodium-1.1.0.jar"]);

        fs::remove_dir(game.mods().join("sodium-1.0.0.jar")).unwrap();
        fs::write(game.mods().join("sodium-1.0.0.jar"), b"s1").unwrap();
        game.apply(&game.plan(&next, 2).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(names(&game), ["sodium-1.1.0.jar"], "removed on the next try");
    }

    #[test]
    fn leftovers_of_a_closed_launcher_go() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        fs::create_dir_all(game.mods()).unwrap();
        fs::write(game.mods().join(".sodium-0.9.0.jar.part"), b"half").unwrap();
        fs::write(game.mods().join("mine.part"), b"the player's").unwrap();
        game.apply(&game.plan(&selection(vec![]), 1).unwrap(), &MemoryFetcher::new(), &mut |_, _| {}).unwrap();
        assert_eq!(names(&game), ["mine.part"]);
    }

    #[test]
    fn a_name_that_only_changes_its_case_keeps_the_jar() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/Sodium-1.0.0.jar", b"s1".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        let next = selection(vec![sel("Sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&next, 2).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(names(&game).len(), 1);
        assert_eq!(fs::read(game.mods().join("Sodium-1.0.0.jar")).unwrap(), b"s1");
        assert_eq!(game.managed().unwrap().files.keys().collect::<Vec<_>>(), ["Sodium-1.0.0.jar"]);
    }

    /// What an update meets while the game runs in another launcher: Java holds its jars open.
    #[cfg(windows)]
    #[test]
    fn a_jar_the_game_holds_open_stops_the_update_and_goes_next_time() {
        use std::os::windows::fs::OpenOptionsExt;
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec())
            .with("https://example.invalid/sodium-1.1.0.jar", b"s2".to_vec());
        let first = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&first, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        let next = selection(vec![sel("sodium", "1.1.0", b"s2")]);
        let held = fs::OpenOptions::new().read(true).share_mode(1).open(game.mods().join("sodium-1.0.0.jar")).unwrap();
        let error = game.apply(&game.plan(&next, 2).unwrap(), &fetcher, &mut |_, _| {}).unwrap_err().to_string();
        assert!(error.contains("sodium-1.0.0.jar is in use"), "{error}");
        drop(held);
        game.apply(&game.plan(&next, 2).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(names(&game), ["sodium-1.1.0.jar"]);
    }

    #[test]
    fn a_damaged_or_cut_mod_is_downloaded_again() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let fetcher = MemoryFetcher::new()
            .with("https://example.invalid/sodium-1.0.0.jar", b"sodium jar".to_vec())
            .with("https://example.invalid/lithium-1.0.0.jar", b"lithium jar".to_vec());
        let set = selection(vec![sel("sodium", "1.0.0", b"sodium jar"), sel("lithium", "1.0.0", b"lithium jar")]);
        game.apply(&game.plan(&set, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();

        fs::write(game.mods().join("sodium-1.0.0.jar"), b"sodium").unwrap(); // cut off
        fs::write(game.mods().join("lithium-1.0.0.jar"), b"lithium JAR").unwrap(); // same size, changed
        let plan = game.plan(&set, 1).unwrap();
        assert_eq!(plan.downloads(), 2, "our own damaged jars are repaired, not called conflicts");
        game.apply(&plan, &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(fs::read(game.mods().join("sodium-1.0.0.jar")).unwrap(), b"sodium jar");
        assert_eq!(fs::read(game.mods().join("lithium-1.0.0.jar")).unwrap(), b"lithium jar");
        assert!(game.plan(&set, 1).unwrap().is_noop());
    }

    /// The first answer is cut off, the second is whole.
    struct CutOnce(MemoryFetcher, std::sync::atomic::AtomicBool);

    impl Fetcher for CutOnce {
        fn send(&self, request: &Request) -> Result<Vec<u8>, FetchError> {
            let mut body = self.0.send(request)?;
            if !self.1.swap(true, std::sync::atomic::Ordering::SeqCst) {
                body.truncate(1);
            }
            Ok(body)
        }
    }

    #[test]
    fn a_download_cut_once_is_asked_again() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let memory = MemoryFetcher::new().with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec());
        let fetcher = CutOnce(memory, Default::default());
        let set = selection(vec![sel("sodium", "1.0.0", b"s1")]);
        game.apply(&game.plan(&set, 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
        assert_eq!(fetcher.0.requested().len(), 2);
        assert_eq!(names(&game), ["sodium-1.0.0.jar"]);

        let wrong = MemoryFetcher::new().with("https://example.invalid/lithium-1.0.0.jar", b"l2".to_vec());
        let next = selection(vec![sel("lithium", "1.0.0", b"l1")]);
        let err = game.apply(&game.plan(&next, 2).unwrap(), &wrong, &mut |_, _| {}).unwrap_err();
        assert_eq!(wrong.requested().len(), 2);
        assert_eq!(
            err.to_string(),
            "lithium: the download arrived damaged twice (wrong SHA-512). Nothing was changed; try again."
        );
        assert_eq!(names(&game), ["sodium-1.0.0.jar"]);
    }

    #[test]
    fn a_selected_file_name_cannot_leave_mods() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path().join("game"));
        for bad in ["../evil.jar", "/tmp/evil.jar", "C:evil.jar", "\\\\server\\evil.jar", "sub/evil.jar", ".hidden.jar"]
        {
            let mut s = sel("evil", "1", b"x");
            s.file.file = bad.into();
            let err = game.plan(&selection(vec![s.clone()]), 1).unwrap_err();
            assert!(matches!(err, InstallError::UnsafeName { .. }), "{bad}: {err}");
            let plan = Plan { actions: vec![Action::Download { selected: s }], serial: 1 };
            let fetcher = MemoryFetcher::new();
            assert!(matches!(game.apply(&plan, &fetcher, &mut |_, _| {}), Err(InstallError::UnsafeName { .. })));
            assert!(fetcher.requested().is_empty());
        }
        assert!(!dir.path().join("evil.jar").exists());
    }

    #[test]
    fn an_update_that_cannot_fit_changes_nothing() {
        let dir = tempfile::tempdir().unwrap();
        let game = GameDir::new(dir.path());
        let mut huge = sel("sodium", "1.0.0", b"s1");
        huge.file.size = u64::MAX / 4;
        let fetcher = MemoryFetcher::new().with("https://example.invalid/sodium-1.0.0.jar", b"s1".to_vec());
        let err = game.apply(&game.plan(&selection(vec![huge]), 1).unwrap(), &fetcher, &mut |_, _| {}).unwrap_err();
        assert!(matches!(err, InstallError::NoSpace(_)), "{err}");
        assert!(fetcher.requested().is_empty());
        assert!(names(&game).is_empty());
    }
}
