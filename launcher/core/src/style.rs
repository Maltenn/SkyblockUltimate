//! The player's look, shared with the mod through two small files in
//! `config/skyblockultimate/` of the game folder (docs/style-builder.md section 4).
//!
//! The launcher asks for a style with `style-request.json`; the mod puts it on at its next start and
//! deletes the file. The mod writes `style.json` (what is worn now) and `styles.json` (the saved
//! ones), which are only read here. The mod's own `settings.json` is never touched.

use std::fs;
use std::io;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::instance::write_atomic;

const VERSION: u32 = 1;
/// Longest code taken; a real one is about 27 characters.
const LONGEST: usize = 256;

/// A saved style, or the one in use (whose name is empty when it is not saved).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Style {
    #[serde(default)]
    pub name: String,
    pub code: String,
}

/// What the Look page starts from.
#[derive(Debug, Default, PartialEq, Serialize)]
pub struct Styles {
    /// Worn now, or waiting for the next start; none before the game has ever run.
    pub current: Option<Style>,
    /// `current` was picked here and the game has not started since.
    pub waiting: bool,
    pub saved: Vec<Style>,
}

#[derive(Serialize, Deserialize)]
struct Request {
    version: u32,
    id: String,
    code: String,
}

#[derive(Deserialize)]
struct InUse {
    version: u32,
    #[serde(flatten)]
    style: Style,
}

#[derive(Deserialize)]
struct Saved {
    version: u32,
    styles: Vec<Style>,
}

fn folder(game_dir: &Path) -> PathBuf {
    game_dir.join("config").join("skyblockultimate")
}

fn read<T: for<'a> Deserialize<'a>>(path: &Path) -> Option<T> {
    serde_json::from_slice(&fs::read(path).ok()?).ok()
}

/// Whether this has the shape of a code. What it means is the mod's business, which checks it again.
pub fn is_code(code: &str) -> bool {
    code.len() <= LONGEST
        && code.strip_prefix("SBU1-").is_some_and(|rest| {
            !rest.is_empty() && rest.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
        })
}

/// Reads what there is; a missing or broken file counts as nothing.
pub fn load(game_dir: &Path) -> Styles {
    let dir = folder(game_dir);
    let request = read::<Request>(&dir.join("style-request.json")).filter(|r| r.version == VERSION && is_code(&r.code));
    let worn = read::<InUse>(&dir.join("style.json")).filter(|s| s.version == VERSION && is_code(&s.style.code));
    let mut saved = read::<Saved>(&dir.join("styles.json")).filter(|s| s.version == VERSION).map(|s| s.styles);
    if let Some(styles) = &mut saved {
        styles.retain(|s| is_code(&s.code));
    }
    Styles {
        waiting: request.is_some(),
        current: request.map(|r| Style { name: String::new(), code: r.code }).or(worn.map(|s| s.style)),
        saved: saved.unwrap_or_default(),
    }
}

/// Leaves a style for the next start of the game, in place of one still waiting.
pub fn request(game_dir: &Path, id: &str, code: &str) -> Result<(), String> {
    if !is_code(code) {
        return Err("That is not a style code.".into());
    }
    let dir = folder(game_dir);
    fs::create_dir_all(&dir).map_err(|e: io::Error| format!("{}: {e}", dir.display()))?;
    let request = Request { version: VERSION, id: id.to_string(), code: code.to_string() };
    write_atomic(&dir.join("style-request.json"), &serde_json::to_vec(&request).unwrap()).map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    const CODE: &str = "SBU1-UgAD4QRw4QC44N3N2Gacya0";

    fn config(dir: &Path, name: &str, text: &str) {
        fs::create_dir_all(folder(dir)).unwrap();
        fs::write(folder(dir).join(name), text).unwrap();
    }

    #[test]
    fn nothing_before_the_first_start() {
        let dir = tempfile::tempdir().unwrap();
        assert_eq!(load(dir.path()), Styles::default());
    }

    #[test]
    fn reads_what_the_mod_wrote() {
        let dir = tempfile::tempdir().unwrap();
        config(dir.path(), "style.json", &format!(r#"{{"version":1,"look":"overhaul","code":"{CODE}"}}"#));
        config(
            dir.path(),
            "styles.json",
            &format!(r#"{{"version":1,"styles":[{{"name":"Farm","code":"{CODE}"}},{{"name":"x","code":"no"}}]}}"#),
        );
        let styles = load(dir.path());
        assert_eq!(styles.current, Some(Style { name: String::new(), code: CODE.into() }));
        assert_eq!(styles.saved, [Style { name: "Farm".into(), code: CODE.into() }]);
        assert!(!styles.waiting);
    }

    #[test]
    fn a_request_waits_for_the_game() {
        let dir = tempfile::tempdir().unwrap();
        config(dir.path(), "style.json", r#"{"version":1,"code":"SBU1-old","name":"Old"}"#);
        request(dir.path(), "a1", "SBU1-first").unwrap();
        request(dir.path(), "a2", CODE).unwrap();
        let text = fs::read_to_string(folder(dir.path()).join("style-request.json")).unwrap();
        assert_eq!(text, format!(r#"{{"version":1,"id":"a2","code":"{CODE}"}}"#));
        let styles = load(dir.path());
        assert!(styles.waiting);
        assert_eq!(styles.current.unwrap().code, CODE);
        assert_eq!(fs::read_dir(folder(dir.path())).unwrap().count(), 2, "no temporary file stays behind");
    }

    #[test]
    fn refuses_what_is_no_code_and_ignores_broken_files() {
        let dir = tempfile::tempdir().unwrap();
        for bad in ["", "SBU1-", "SBU2-abc", "SBU1-a b", "SBU1-\"", &format!("SBU1-{}", "a".repeat(300))] {
            assert!(request(dir.path(), "a", bad).is_err(), "{bad}");
        }
        for text in ["", "[]", r#"{"version":2,"code":"SBU1-a","styles":[],"id":"b"}"#, r#"{"version":1}"#] {
            for name in ["style.json", "styles.json", "style-request.json"] {
                config(dir.path(), name, text);
            }
            assert_eq!(load(dir.path()), Styles::default(), "{text}");
        }
    }
}
