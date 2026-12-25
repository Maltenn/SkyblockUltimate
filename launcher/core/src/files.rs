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

/// Bytes kept free beyond a download: the game writes logs and the system needs room to breathe.
const SPARE: u64 = 64 * 1024 * 1024;

/// Not enough room for a download, said before it starts rather than halfway through.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
#[error("Not enough free disk space: {} needed, {} free. Free some space and try again.", size_text(*.need), size_text(*.free))]
pub struct NoSpace {
    pub need: u64,
    pub free: u64,
}

/// A size for people: `1.4 GB`, `320 MB`, `12 KB`.
pub fn size_text(bytes: u64) -> String {
    const UNITS: [&str; 4] = ["KB", "MB", "GB", "TB"];
    let mut value = bytes as f64 / 1024.0;
    let mut unit = 0;
    while value >= 1024.0 && unit < UNITS.len() - 1 {
        value /= 1024.0;
        unit += 1;
    }
    if value >= 10.0 { format!("{value:.0} {}", UNITS[unit]) } else { format!("{value:.1} {}", UNITS[unit]) }
}

/// Free bytes for this user on the disk that holds `path` (or its nearest existing parent). `None`
/// when the system does not say; then nothing is refused.
pub fn free_space(path: &Path) -> Option<u64> {
    let existing = path.ancestors().find(|p| p.exists())?;
    free_at(existing)
}

#[cfg(unix)]
fn free_at(path: &Path) -> Option<u64> {
    use std::os::unix::ffi::OsStrExt;
    let name = std::ffi::CString::new(path.as_os_str().as_bytes()).ok()?;
    let mut stat = std::mem::MaybeUninit::<libc::statvfs>::uninit();
    // SAFETY: `name` is a valid C string and `stat` is written by the call before it is read.
    if unsafe { libc::statvfs(name.as_ptr(), stat.as_mut_ptr()) } != 0 {
        return None;
    }
    // SAFETY: statvfs returned 0, so it filled `stat`.
    let stat = unsafe { stat.assume_init() };
    #[allow(clippy::useless_conversion)] // the field types differ between Linux and macOS
    Some(u64::from(stat.f_bavail).saturating_mul(u64::from(stat.f_frsize)))
}

#[cfg(windows)]
fn free_at(path: &Path) -> Option<u64> {
    use std::os::windows::ffi::OsStrExt;
    let wide: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
    let mut free = 0u64;
    // SAFETY: `wide` is NUL-terminated and `free` outlives the call; the other outputs may be null.
    let ok = unsafe {
        windows_sys::Win32::Storage::FileSystem::GetDiskFreeSpaceExW(
            wide.as_ptr(),
            &mut free,
            std::ptr::null_mut(),
            std::ptr::null_mut(),
        )
    };
    (ok != 0).then_some(free)
}

#[cfg(not(any(unix, windows)))]
fn free_at(_: &Path) -> Option<u64> {
    None
}

/// Refuses when `bytes` (plus a little spare) do not fit on the disk that holds `dir`. Nothing to download
/// always fits: an installed game starts on a nearly full disk.
pub fn room_for(dir: &Path, bytes: u64) -> Result<(), NoSpace> {
    fits(bytes, free_space(dir))
}

fn fits(bytes: u64, free: Option<u64>) -> Result<(), NoSpace> {
    let need = bytes.saturating_add(SPARE);
    match free {
        Some(free) if bytes > 0 && free < need => Err(NoSpace { need, free }),
        _ => Ok(()),
    }
}

/// Writes `bytes` to the temporary file `tmp` and makes sure they reach the disk, so that the
/// rename that follows never puts an empty or half file in place.
pub fn write_part(tmp: &Path, bytes: &[u8], executable: bool) -> io::Result<()> {
    let mut file = File::create(tmp)?;
    file.write_all(bytes)?;
    #[cfg(unix)]
    if executable {
        use std::os::unix::fs::PermissionsExt;
        file.set_permissions(fs::Permissions::from_mode(0o755))?;
    }
    #[cfg(not(unix))]
    let _ = executable;
    file.sync_all()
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
    fn disk_space_is_known_and_a_download_too_large_is_refused() {
        let dir = tempfile::tempdir().unwrap();
        let free = free_space(&dir.path().join("not/made/yet")).expect("this system reports free space");
        assert!(free > 0);
        room_for(dir.path(), 1).unwrap();
        let refused = room_for(dir.path(), u64::MAX / 2).unwrap_err();
        assert!(refused.need > refused.free);
        assert!(refused.to_string().starts_with("Not enough free disk space:"), "{refused}");
        fits(0, Some(SPARE - 1)).expect("an installed game starts on a nearly full disk");
        assert!(fits(1, Some(SPARE)).is_err());
        assert_eq!(size_text(1536), "1.5 KB");
        assert_eq!(size_text(320 * 1024 * 1024), "320 MB");
        assert_eq!(size_text(3 * 1024 * 1024 * 1024 / 2), "1.5 GB");
    }

    #[test]
    fn a_part_file_is_whole_and_executable_when_asked() {
        let dir = tempfile::tempdir().unwrap();
        let tmp = dir.path().join("java.part");
        write_part(&tmp, b"bin", true).unwrap();
        assert_eq!(fs::read(&tmp).unwrap(), b"bin");
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            assert_eq!(fs::metadata(&tmp).unwrap().permissions().mode() & 0o111, 0o111);
        }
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
