//! Writing files so that nothing is ever half there, on Windows too: a scanner or the search indexer
//! may hold a file for a moment, and a power cut may empty one that was only just renamed.

use std::ffi::OsString;
use std::fs::{self, File};
use std::io::{self, Write};
use std::path::{Path, PathBuf};
use std::process::Stdio;
use std::time::Duration;

/// `path` with `suffix` after its **whole** name. Two files that differ only in their extension
/// (`java.exe` and `java.dll` of the Java runtime) must never share a temporary file.
pub fn beside(path: &Path, suffix: &str) -> PathBuf {
    let mut name = path.file_name().map(OsString::from).unwrap_or_default();
    name.push(suffix);
    path.with_file_name(name)
}

/// Moves `tmp` over `dest`. On Windows another program holding either file for a moment (a virus
/// scanner, the indexer) makes that fail, so it is tried for about a second.
pub fn replace(tmp: &Path, dest: &Path) -> io::Result<()> {
    patiently(|| fs::rename(tmp, dest))
}

fn patiently<T>(mut action: impl FnMut() -> io::Result<T>) -> io::Result<T> {
    let mut tries = 0;
    loop {
        match action() {
            Err(e) if cfg!(windows) && in_use(&e) && tries < 10 => {
                tries += 1;
                std::thread::sleep(Duration::from_millis(100));
            }
            result => return result,
        }
    }
}

/// Another program has the file, or we may not change it: Windows says 5 (access denied),
/// 32 (sharing violation) or 33 (lock violation).
fn in_use(e: &io::Error) -> bool {
    e.kind() == io::ErrorKind::PermissionDenied || (cfg!(windows) && matches!(e.raw_os_error(), Some(5 | 32 | 33)))
}

/// Writes through a temporary file and a rename. The bytes reach the disk before the rename does, so
/// not even a power cut leaves half a file.
pub fn write_atomic(path: &Path, bytes: &[u8]) -> io::Result<()> {
    let tmp = beside(path, ".tmp");
    let written = (|| {
        let mut file = File::create(&tmp)?;
        file.write_all(bytes)?;
        file.sync_all()
    })();
    written.and_then(|()| replace(&tmp, path)).inspect_err(|_| {
        let _ = fs::remove_file(&tmp);
    })
}

/// What a file problem means for the player, in one or two short sentences.
pub fn explain(path: &Path, e: &io::Error) -> String {
    let name = path.file_name().unwrap_or(path.as_os_str()).to_string_lossy();
    match e.kind() {
        io::ErrorKind::StorageFull | io::ErrorKind::QuotaExceeded => {
            "The disk is full. Free some space and try again.".into()
        }
        _ if in_use(e) => format!("{name} is in use or protected. Close the game and try again."),
        _ => format!("{}: {e}", path.display()),
    }
}

/// Whether a path from a downloaded list stays inside the folder it is joined to, on every system:
/// no `..`, no empty part, no drive or stream (`:`), no backslash.
pub fn stays_inside(path: &str) -> bool {
    !path.contains(['\\', ':', '\0']) && path.split('/').all(|p| !matches!(p, "" | "." | ".."))
}

#[derive(Debug, thiserror::Error)]
pub enum LockError {
    #[error("The game is still running. Close it first, then try again.")]
    Busy,
    #[error("{0}")]
    Io(String),
}

/// Held while the files of our own instance change and while the game runs. The game gets it as its
/// standard input, so the system frees it when the game ends, also when the launcher was closed and
/// opened again meanwhile, or opened twice.
#[derive(Debug)]
pub struct GameLock(File);

impl GameLock {
    pub fn take(path: &Path) -> Result<Self, LockError> {
        let io = |e: io::Error| LockError::Io(explain(path, &e));
        if let Some(dir) = path.parent() {
            fs::create_dir_all(dir).map_err(io)?;
        }
        let mut options = fs::OpenOptions::new();
        options.read(true).write(true).create(true).truncate(false);
        #[cfg(windows)]
        {
            use std::os::windows::fs::OpenOptionsExt;
            // Nobody else may open it while a handle lives, ours or the game's.
            options.share_mode(0);
            match patiently(|| options.open(path)) {
                Ok(file) => Ok(GameLock(file)),
                Err(e) if e.raw_os_error() == Some(32) => Err(LockError::Busy),
                Err(e) => Err(io(e)),
            }
        }
        #[cfg(not(windows))]
        {
            let file = options.open(path).map_err(io)?;
            match file.try_lock() {
                Ok(()) => Ok(GameLock(file)),
                Err(fs::TryLockError::WouldBlock) => Err(LockError::Busy),
                Err(fs::TryLockError::Error(e)) => Err(io(e)),
            }
        }
    }

    /// Hands the lock to a program about to start. The file is empty, so the program reads nothing.
    pub fn into_stdin(self) -> Stdio {
        self.0.into()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn temporary_names_keep_the_extension() {
        let a = beside(Path::new("bin/java.exe"), ".part");
        assert_eq!(a, Path::new("bin/java.exe.part"));
        assert_ne!(a, beside(Path::new("bin/java.dll"), ".part"));
    }

    #[test]
    fn replaces_an_existing_file_and_cleans_up_after_a_failure() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("Jörg Müller 日本").join("settings.json");
        fs::create_dir_all(path.parent().unwrap()).unwrap();
        write_atomic(&path, b"one").unwrap();
        write_atomic(&path, b"two").unwrap();
        assert_eq!(fs::read(&path).unwrap(), b"two");
        assert_eq!(fs::read_dir(path.parent().unwrap()).unwrap().count(), 1);

        let folder_in_the_way = dir.path().join("full");
        fs::create_dir_all(folder_in_the_way.join("x")).unwrap();
        assert!(write_atomic(&folder_in_the_way, b"x").is_err());
        assert!(!dir.path().join("full.tmp").exists());
    }

    #[test]
    fn paths_that_leave_the_folder_are_refused() {
        for ok in ["bin/java.exe", "legal/java.base/LICENSE", "a/..b"] {
            assert!(stays_inside(ok), "{ok}");
        }
        for bad in ["../a", "a/../../b", "/etc/x", "C:/x", "C:x", "a\\..\\..\\b", "\\\\host\\x", "", "a//b", "a/./b"] {
            assert!(!stays_inside(bad), "{bad}");
        }
    }

    #[test]
    fn file_problems_say_what_to_do() {
        let full = io::Error::from(io::ErrorKind::StorageFull);
        assert!(explain(Path::new("a/b.jar"), &full).contains("disk is full"));
        let denied = io::Error::from(io::ErrorKind::PermissionDenied);
        assert_eq!(
            explain(Path::new("a/b.jar"), &denied),
            "b.jar is in use or protected. Close the game and try again."
        );
    }

    #[test]
    fn the_lock_lives_as_long_as_the_game() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("instances").join("game.lock");
        let lock = GameLock::take(&path).unwrap();
        assert!(matches!(GameLock::take(&path), Err(LockError::Busy)), "a second launcher waits");

        let mut game = if cfg!(windows) {
            let mut c = std::process::Command::new("ping");
            c.args(["-n", "30", "127.0.0.1"]).stdout(Stdio::null());
            c
        } else {
            let mut c = std::process::Command::new("sleep");
            c.arg("30");
            c
        };
        let mut child = game.stdin(lock.into_stdin()).spawn().unwrap();
        drop(game);
        assert!(matches!(GameLock::take(&path), Err(LockError::Busy)), "the launcher let go, the game did not");
        child.kill().unwrap();
        child.wait().unwrap();
        GameLock::take(&path).unwrap();
    }
}
