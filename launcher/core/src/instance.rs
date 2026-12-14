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
use crate::hash::sha512_hex;
use crate::modules::{Selected, Selection};

const STATE_DIR: &str = ".sbu-launcher";
const STATE_FILE: &str = "managed.json";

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
    #[error("{path}: {source}")]
    Io { path: PathBuf, source: io::Error },
    #[error("download of {id} failed: {source}")]
    Fetch { id: String, source: FetchError },
    #[error("{id}: downloaded file does not match the manifest ({what}); nothing was changed")]
    Mismatch { id: String, what: String },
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
        let path = self.state_path();
        match fs::read(&path) {
            Ok(bytes) => Ok(serde_json::from_slice(&bytes).unwrap_or_default()),
            Err(e) if e.kind() == io::ErrorKind::NotFound => Ok(Managed::default()),
            Err(e) => Err(io_err(&path)(e)),
        }
    }

    fn save_managed(&self, managed: &Managed) -> Result<(), InstallError> {
        let path = self.state_path();
        let dir = path.parent().unwrap();
        fs::create_dir_all(dir).map_err(io_err(dir))?;
        write_atomic(&path, &serde_json::to_vec_pretty(managed).unwrap())
    }

    /// Compares what is on disk with what the selection wants. Reads files, writes nothing.
    pub fn plan(&self, selection: &Selection, serial: u64) -> Result<Plan, InstallError> {
        let managed = self.managed()?;
        let mods = self.mods();
        let mut actions = Vec::new();
        for sel in &selection.install {
            let f = &sel.file;
            let path = mods.join(&f.file);
            let on_disk = match fs::read(&path) {
                Ok(bytes) => Some(sha512_hex(&bytes)),
                Err(e) if e.kind() == io::ErrorKind::NotFound => None,
                Err(e) => return Err(io_err(&path)(e)),
            };
            let ours = managed.files.contains_key(&f.file);
            let matches = on_disk.as_deref().is_some_and(|h| h.eq_ignore_ascii_case(&f.sha512));
            actions.push(match (on_disk.is_some(), ours, matches) {
                (true, true, true) => {
                    if managed.files[&f.file].sha512.eq_ignore_ascii_case(&f.sha512) {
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
            if !selection.install.iter().any(|s| &s.file.file == file) {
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
        let mut managed = self.managed()?;
        let total = plan.downloads();
        let mut done = 0;

        // 1. Download and verify everything into hidden temporary files (Fabric ignores them).
        let mut staged: Vec<(PathBuf, PathBuf, &Selected)> = Vec::new();
        let result = (|| {
            for action in &plan.actions {
                if let Action::Download { selected } = action {
                    let f = &selected.file;
                    let request = Request::Get { url: f.url.clone(), bearer: selected.bearer.clone() };
                    let bytes =
                        fetcher.send(&request).map_err(|source| InstallError::Fetch { id: f.id.clone(), source })?;
                    if bytes.len() as u64 != f.size {
                        return Err(InstallError::Mismatch {
                            id: f.id.clone(),
                            what: format!("size {} != {}", bytes.len(), f.size),
                        });
                    }
                    if !f.expected().matches(&bytes) {
                        return Err(InstallError::Mismatch { id: f.id.clone(), what: "sha512".into() });
                    }
                    let tmp = mods.join(format!(".{}.part", f.file));
                    fs::write(&tmp, &bytes).map_err(io_err(&tmp))?;
                    staged.push((tmp, mods.join(&f.file), selected));
                    done += 1;
                    progress(done, total);
                }
            }
            Ok(())
        })();
        if let Err(e) = result {
            for (tmp, _, _) in &staged {
                let _ = fs::remove_file(tmp);
            }
            return Err(e);
        }

        // 2. Move new files into place.
        for (tmp, dest, selected) in &staged {
            fs::rename(tmp, dest).map_err(io_err(dest))?;
            record(&mut managed, selected);
        }
        for action in &plan.actions {
            if let Action::Adopt { selected } = action {
                record(&mut managed, selected);
            }
        }
        // 3. Only now remove what the new set no longer has.
        for action in &plan.actions {
            if let Action::Remove { file } = action {
                let path = mods.join(file);
                match fs::remove_file(&path) {
                    Ok(()) => {}
                    Err(e) if e.kind() == io::ErrorKind::NotFound => {}
                    Err(e) => return Err(io_err(&path)(e)),
                }
                managed.files.remove(file);
            }
        }
        managed.serial = managed.serial.max(plan.serial);
        self.save_managed(&managed)?;
        Ok(managed)
    }
}

fn record(managed: &mut Managed, selected: &Selected) {
    let f = &selected.file;
    managed.files.insert(
        f.file.clone(),
        ManagedFile { id: f.id.clone(), version: f.version.clone(), sha512: f.sha512.to_ascii_lowercase() },
    );
}

/// Writes through a temporary file and a rename, so a crash never leaves half a file.
pub fn write_atomic(path: &Path, bytes: &[u8]) -> Result<(), InstallError> {
    let tmp = path.with_extension("tmp");
    fs::write(&tmp, bytes).map_err(io_err(&tmp))?;
    fs::rename(&tmp, path).map_err(io_err(path))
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
}
