//! The signed content manifest: one JSON file per channel (`stable`, `beta`) that lists every jar
//! the launcher installs (our mod, its dependencies, closed modules, performance mods) with its
//! size and SHA-512. Same trust model as the data repository (`docs/data-repo.md`): an Ed25519
//! signature over the exact bytes, several public keys built in so a key can be rotated, and a
//! serial number that never goes down (no rollback to an older, vulnerable set).

use base64::Engine;
use ed25519_dalek::{Signature, VerifyingKey};
use serde::{Deserialize, Serialize};

use crate::fetch::Fetcher;
use crate::files;
use crate::hash::Expected;

pub const SCHEMA: u32 = 1;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ContentManifest {
    pub schema: u32,
    /// `stable` or `beta`.
    pub channel: String,
    /// Increases with every publish. The launcher refuses a manifest older than one it has used.
    pub serial: u64,
    pub published: String,
    pub minecraft: String,
    pub fabric_loader: String,
    pub java: u32,
    pub files: Vec<ManifestFile>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase")]
pub struct ManifestFile {
    /// Stable id, e.g. `skyblockultimate`, `fabric-api`, `sodium`, `sbu-cosmetics`.
    pub id: String,
    pub kind: Kind,
    /// Semver for our own jars (mod, modules); anything for others (Modrinth's version name).
    pub version: String,
    /// File name written into `mods/`.
    pub file: String,
    pub url: String,
    pub size: u64,
    pub sha512: String,
    /// SPDX id, shown in the launcher's About screen. `LicenseRef-SBU-Closed` for closed modules.
    pub license: String,
    /// A player may switch it off (performance mods) or on (`default_on: false`).
    #[serde(default)]
    pub optional: bool,
    #[serde(default = "yes")]
    pub default_on: bool,
    /// Who may download it (closed modules need a signed-in launcher session).
    #[serde(default)]
    pub access: Access,
    /// Other entries this one needs, as `id` to a semver requirement, e.g.
    /// `{"skyblockultimate": ">=0.2.0, <0.3.0"}`. Checked before anything is written.
    #[serde(default)]
    pub requires: std::collections::BTreeMap<String, String>,
    /// Optional entries the game does not start without when this one is in, by id (Iris needs Sodium). Any
    /// version: Modrinth's version names are not semver.
    #[serde(default)]
    pub needs: Vec<String>,
}

fn yes() -> bool {
    true
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq, Hash, PartialOrd, Ord)]
#[serde(rename_all = "kebab-case")]
pub enum Kind {
    /// Skyblock Ultimate itself (open source).
    Mod,
    /// Fabric API, the Hypixel Mod API mod: things our mod depends on.
    Dependency,
    /// A closed add-on module of ours (docs/client.md §3). Only installed by the launcher.
    Module,
    /// Sodium and friends, downloaded unmodified from their own host.
    Performance,
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq, Default)]
#[serde(rename_all = "kebab-case")]
pub enum Access {
    #[default]
    Public,
    /// Download URL answers only with a launcher session token (docs/launcher.md §6).
    SignedIn,
    /// Signed in and an Ultimate+ supporter (the large paid client features, decisions.md
    /// 2026-12-14). The backend checks the entitlement again on download.
    Supporter,
}

impl ManifestFile {
    pub fn expected(&self) -> Expected {
        Expected::Sha512(self.sha512.clone())
    }
}

#[derive(Debug, thiserror::Error, PartialEq)]
pub enum ManifestError {
    #[error("no signing key is built in; refusing unsigned content")]
    NoKeys,
    #[error("The mod list isn't signed by us, so it was not used. Try again later.")]
    BadSignature,
    #[error("signature file is not valid base64 Ed25519")]
    MalformedSignature,
    #[error("manifest is not valid JSON: {0}")]
    Json(String),
    #[error("This launcher is too old for the current mods (list {0}, launcher {SCHEMA}); get the newest one")]
    Schema(u32),
    #[error("manifest serial {got} is older than {seen}, already used here (rollback refused)")]
    Rollback { got: u64, seen: u64 },
    #[error("{0}")]
    Invalid(String),
}

/// Public keys the launcher trusts, as base64 of the raw 32-byte Ed25519 key, one per line
/// (`#` comments allowed), the same format as the mod's `data-keys.txt`.
#[derive(Debug, Clone, Default)]
pub struct TrustedKeys(Vec<VerifyingKey>);

impl TrustedKeys {
    pub fn parse(text: &str) -> Result<Self, ManifestError> {
        let mut keys = Vec::new();
        for line in text.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')) {
            let raw = base64::engine::general_purpose::STANDARD
                .decode(line)
                .map_err(|_| ManifestError::Invalid(format!("bad key line: {line}")))?;
            let raw: [u8; 32] = raw.try_into().map_err(|_| ManifestError::Invalid("key is not 32 bytes".into()))?;
            let key =
                VerifyingKey::from_bytes(&raw).map_err(|_| ManifestError::Invalid("not an Ed25519 key".into()))?;
            // A small-order key accepts forged signatures for any text.
            if key.is_weak() {
                return Err(ManifestError::Invalid("weak Ed25519 key".into()));
            }
            keys.push(key);
        }
        Ok(Self(keys))
    }

    /// Weak (small-order) keys are dropped: they would accept forged signatures.
    pub fn from_keys(keys: Vec<VerifyingKey>) -> Self {
        Self(keys.into_iter().filter(|k| !k.is_weak()).collect())
    }

    pub fn is_empty(&self) -> bool {
        self.0.is_empty()
    }

    /// Checks `signature_b64` (the `.sig` file's text) over exactly `bytes`.
    pub fn verify(&self, bytes: &[u8], signature_b64: &str) -> Result<(), ManifestError> {
        if self.0.is_empty() {
            return Err(ManifestError::NoKeys);
        }
        let raw = base64::engine::general_purpose::STANDARD
            .decode(signature_b64.trim())
            .map_err(|_| ManifestError::MalformedSignature)?;
        let sig = Signature::from_slice(&raw).map_err(|_| ManifestError::MalformedSignature)?;
        // Strict: no malleable signatures, no small-order points.
        if self.0.iter().any(|k| k.verify_strict(bytes, &sig).is_ok()) {
            Ok(())
        } else {
            Err(ManifestError::BadSignature)
        }
    }
}

impl ContentManifest {
    /// Verifies the signature, parses, checks the schema, rollback and internal consistency.
    /// `last_serial` is the highest serial this install has applied (0 on first run).
    pub fn verify_and_parse(
        bytes: &[u8],
        signature_b64: &str,
        keys: &TrustedKeys,
        last_serial: u64,
    ) -> Result<Self, ManifestError> {
        keys.verify(bytes, signature_b64)?;
        let manifest = Self::parse(bytes, false)?;
        if manifest.serial < last_serial {
            return Err(ManifestError::Rollback { got: manifest.serial, seen: last_serial });
        }
        Ok(manifest)
    }

    /// The manifest published at `url` (its signature at `url.sig`). A good one is kept in `cache`, and
    /// used when the server is down, unreachable or in the middle of a publish: what is installed
    /// keeps starting. The saved copy goes through the same checks. A manifest too new for this launcher is
    /// always reported, since only a newer launcher helps.
    pub fn fetch_or_saved(
        fetcher: &dyn Fetcher,
        url: &str,
        cache: &std::path::Path,
        keys: &TrustedKeys,
        last_serial: u64,
    ) -> Result<Self, String> {
        let sig_path = files::beside(cache, ".sig");
        let saved = || {
            let (bytes, sig) = std::fs::read(cache).ok().zip(std::fs::read_to_string(&sig_path).ok())?;
            Self::verify_and_parse(&bytes, &sig, keys, last_serial).ok()
        };
        // The saved copy passed the same checks, so its serial is a floor too: a download older than it is a
        // rollback even when `last_serial` lags (a list loaded but not yet installed).
        let last_serial = saved().map_or(last_serial, |m| m.serial.max(last_serial));
        let fetched = (|| {
            let bytes = fetcher.get(url).map_err(|e| (e.to_string(), false))?;
            let sig = fetcher.get(&format!("{url}.sig")).map_err(|e| (e.to_string(), false))?;
            let manifest = Self::verify_and_parse(&bytes, &String::from_utf8_lossy(&sig), keys, last_serial)
                .map_err(|e| (e.to_string(), matches!(e, ManifestError::Schema(_))))?;
            Ok((manifest, bytes, sig))
        })();
        match fetched {
            Ok((manifest, bytes, sig)) => {
                // Best effort: without the copy the next start needs the server.
                if let Some(dir) = cache.parent()
                    && std::fs::create_dir_all(dir).is_ok()
                {
                    let _ = files::write_atomic(cache, &bytes).and_then(|()| files::write_atomic(&sig_path, &sig));
                }
                Ok(manifest)
            }
            Err((message, true)) => Err(message),
            Err((message, false)) => saved().ok_or(message),
        }
    }

    /// Parses and validates without a signature, and allows `file://` URLs. Only for local
    /// development builds (`SBU_DEV_MANIFEST`), never for anything downloaded.
    pub fn parse_unsigned(bytes: &[u8]) -> Result<Self, ManifestError> {
        Self::parse(bytes, true)
    }

    fn parse(bytes: &[u8], dev: bool) -> Result<Self, ManifestError> {
        #[derive(Deserialize)]
        struct Head {
            schema: u32,
        }
        let json = |e: serde_json::Error| ManifestError::Json(e.to_string());
        // Asked first: the rest of a newer list may not be readable here at all.
        let head: Head = serde_json::from_slice(bytes).map_err(json)?;
        if head.schema > SCHEMA {
            return Err(ManifestError::Schema(head.schema));
        }
        let manifest: ContentManifest = serde_json::from_slice(bytes).map_err(json)?;
        manifest.validate(dev)?;
        Ok(manifest)
    }

    fn validate(&self, dev: bool) -> Result<(), ManifestError> {
        let mut ids = std::collections::HashSet::new();
        let mut names = std::collections::HashSet::new();
        for f in &self.files {
            if !ids.insert(&f.id) {
                return Err(ManifestError::Invalid(format!("duplicate id {}", f.id)));
            }
            if !names.insert(f.file.to_ascii_lowercase()) {
                return Err(ManifestError::Invalid(format!("duplicate file name {}", f.file)));
            }
            if !safe_id(&f.id) {
                return Err(ManifestError::Invalid(format!("unsafe id {:?}", f.id)));
            }
            if !safe_file_name(&f.file) {
                return Err(ManifestError::Invalid(format!("unsafe file name {:?}", f.file)));
            }
            if !(safe_https_url(&f.url) || (dev && f.url.starts_with("file://"))) {
                return Err(ManifestError::Invalid(format!("{}: only plain https downloads are allowed", f.id)));
            }
            if f.sha512.len() != 128 || !f.sha512.bytes().all(|b| b.is_ascii_hexdigit()) {
                return Err(ManifestError::Invalid(format!("{}: sha512 must be 128 hex characters", f.id)));
            }
            // A download that needs the player's token goes to our own servers only, never to a
            // host the token was not made for.
            if f.access != Access::Public && !f.url.starts_with("file://") && !own_host(&f.url) {
                return Err(ManifestError::Invalid(format!(
                    "{}: closed modules download from skyblockultimate.com only",
                    f.id
                )));
            }
            if f.kind == Kind::Module && f.access == Access::Public {
                return Err(ManifestError::Invalid(format!(
                    "{}: closed modules need access signed-in or supporter",
                    f.id
                )));
            }
            // Our own jars carry semver so `requires` can range over them; Modrinth version names
            // ("mc26.4-0.7.0-fabric") are kept as they are.
            if matches!(f.kind, Kind::Mod | Kind::Module) {
                semver::Version::parse(&f.version)
                    .map_err(|_| ManifestError::Invalid(format!("{}: version {} is not semver", f.id, f.version)))?;
            }
            for (dep, req) in &f.requires {
                semver::VersionReq::parse(req)
                    .map_err(|_| ManifestError::Invalid(format!("{}: bad requirement {dep} {req}", f.id)))?;
            }
        }
        if !self.files.iter().any(|f| f.kind == Kind::Mod) {
            return Err(ManifestError::Invalid("no mod entry".into()));
        }
        Ok(())
    }

    pub fn file(&self, id: &str) -> Option<&ManifestFile> {
        self.files.iter().find(|f| f.id == id)
    }
}

/// A plain file name: no directories, no `..`, no Windows-reserved characters or device names
/// (`nul.jar` is the null device on Windows), ends in `.jar`.
pub fn safe_file_name(name: &str) -> bool {
    let stem = name.split('.').next().unwrap_or("").to_ascii_lowercase();
    let device = matches!(stem.as_str(), "con" | "prn" | "aux" | "nul" | "conin$" | "conout$")
        || ((stem.starts_with("com") || stem.starts_with("lpt"))
            && stem.len() == 4
            && stem.as_bytes()[3].is_ascii_digit());
    !name.is_empty()
        && name.len() <= 128
        && name.ends_with(".jar")
        && !name.starts_with('.')
        && !device
        && name.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '_' | '.' | '+'))
}

/// An entry id: it names settings, skip reasons and the managed-files record, so letters, digits, `-`, `_`
/// and `.` only, and never a path.
pub fn safe_id(id: &str) -> bool {
    !id.is_empty()
        && id.len() <= 64
        && !id.starts_with('.')
        && id.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '_' | '.'))
}

/// Our own servers: `skyblockultimate.com` and its subdomains (call only after `safe_https_url`).
pub fn own_host(url: &str) -> bool {
    let host = url.strip_prefix("https://").unwrap_or("").split(['/', '?', '#']).next().unwrap_or("");
    let host = host.to_ascii_lowercase();
    host == "skyblockultimate.com" || host.ends_with(".skyblockultimate.com")
}

/// `https://host/path` with nothing that can make a host mean something else: no user info (`@`), no
/// backslash, spaces or control characters, and a host of letters, digits, `-` and `.`.
fn safe_https_url(url: &str) -> bool {
    let Some(rest) = url.strip_prefix("https://") else { return false };
    let host = rest.split(['/', '?', '#']).next().unwrap_or("");
    !host.is_empty()
        && host.chars().all(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '.'))
        && url.chars().all(|c| c.is_ascii_graphic() && c != '\\')
}

#[cfg(test)]
mod tests {
    use super::*;
    use ed25519_dalek::{Signer, SigningKey, Verifier};

    pub(crate) fn sample() -> String {
        let h = "a".repeat(128);
        format!(
            r#"{{"schema":1,"channel":"stable","serial":7,"published":"2026-12-14T00:00:00Z",
            "minecraft":"26.4","fabricLoader":"0.20.1","java":25,"files":[
            {{"id":"skyblockultimate","kind":"mod","version":"0.2.0","file":"skyblockultimate-0.2.0.jar",
              "url":"https://example.invalid/sbu.jar","size":3,"sha512":"{h}","license":"LGPL-3.0-or-later"}},
            {{"id":"sbu-cosmetics","kind":"module","version":"0.1.0","file":"sbu-cosmetics-0.1.0.jar",
              "url":"https://dl.skyblockultimate.com/c.jar","size":3,"sha512":"{h}","license":"LicenseRef-SBU-Closed",
              "access":"signed-in","requires":{{"skyblockultimate":">=0.2.0, <0.3.0"}}}}]}}"#
        )
    }

    fn signed(key: &SigningKey, text: &str) -> String {
        base64::engine::general_purpose::STANDARD.encode(key.sign(text.as_bytes()).to_bytes())
    }

    #[test]
    fn accepts_a_signed_manifest_and_any_listed_key() {
        let old = SigningKey::from_bytes(&[1; 32]);
        let new = SigningKey::from_bytes(&[2; 32]);
        let keys = TrustedKeys::from_keys(vec![old.verifying_key(), new.verifying_key()]);
        let text = sample();
        let m = ContentManifest::verify_and_parse(text.as_bytes(), &signed(&new, &text), &keys, 0).unwrap();
        assert_eq!(m.serial, 7);
        assert_eq!(m.file("sbu-cosmetics").unwrap().access, Access::SignedIn);
        assert!(m.file("skyblockultimate").unwrap().default_on);
    }

    #[test]
    fn refuses_tampering_unknown_keys_rollback_and_no_keys() {
        let key = SigningKey::from_bytes(&[1; 32]);
        let keys = TrustedKeys::from_keys(vec![key.verifying_key()]);
        let text = sample();
        let sig = signed(&key, &text);
        let tampered = text.replace("0.2.0.jar", "0.2.1.jar");
        assert_eq!(
            ContentManifest::verify_and_parse(tampered.as_bytes(), &sig, &keys, 0),
            Err(ManifestError::BadSignature)
        );
        let stranger = SigningKey::from_bytes(&[9; 32]);
        assert_eq!(
            ContentManifest::verify_and_parse(text.as_bytes(), &signed(&stranger, &text), &keys, 0),
            Err(ManifestError::BadSignature)
        );
        assert_eq!(
            ContentManifest::verify_and_parse(text.as_bytes(), &sig, &keys, 8),
            Err(ManifestError::Rollback { got: 7, seen: 8 })
        );
        assert_eq!(
            ContentManifest::verify_and_parse(text.as_bytes(), &sig, &TrustedKeys::default(), 0),
            Err(ManifestError::NoKeys)
        );
    }

    #[test]
    fn local_files_only_in_unsigned_dev_manifests() {
        let key = SigningKey::from_bytes(&[1; 32]);
        let keys = TrustedKeys::from_keys(vec![key.verifying_key()]);
        let text = sample().replace("https://dl.skyblockultimate.com/c.jar", "file:///tmp/c.jar");
        assert!(ContentManifest::parse_unsigned(text.as_bytes()).is_ok());
        assert!(matches!(
            ContentManifest::verify_and_parse(text.as_bytes(), &signed(&key, &text), &keys, 0),
            Err(ManifestError::Invalid(_))
        ));
    }

    #[test]
    fn key_file_format_matches_the_data_repo() {
        let key = SigningKey::from_bytes(&[3; 32]);
        let line = base64::engine::general_purpose::STANDARD.encode(key.verifying_key().to_bytes());
        let keys = TrustedKeys::parse(&format!("# comment\n\n{line}\n")).unwrap();
        assert!(!keys.is_empty());
        assert!(TrustedKeys::parse("not base64!").is_err());
    }

    #[test]
    fn a_weak_key_accepts_nothing() {
        // The identity point: with it, R = identity and s = 0 would pass a lax check for any text.
        let mut identity = [0u8; 32];
        identity[0] = 1;
        let line = base64::engine::general_purpose::STANDARD.encode(identity);
        assert!(TrustedKeys::parse(&line).is_err());
        let weak = VerifyingKey::from_bytes(&identity).unwrap();
        assert!(TrustedKeys::from_keys(vec![weak]).is_empty());
        let mut forged = [0u8; 64];
        forged[0] = 1;
        assert!(weak.verify(sample().as_bytes(), &Signature::from_bytes(&forged)).is_ok(), "the lax check is fooled");
        let forged = base64::engine::general_purpose::STANDARD.encode(forged);
        let keys = TrustedKeys(vec![weak]);
        assert_eq!(keys.verify(sample().as_bytes(), &forged), Err(ManifestError::BadSignature));
    }

    #[test]
    fn rejects_unsafe_entries() {
        for (from, to) in [
            ("sbu-cosmetics-0.1.0.jar", "../evil.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "http://example.invalid/c.jar"),
            (r#""access":"signed-in","#, ""),
            ("\"version\":\"0.1.0\"", "\"version\":\"one\""),
        ] {
            let text = sample().replacen(from, to, 1);
            assert!(matches!(ContentManifest::parse_unsigned(text.as_bytes()), Err(ManifestError::Invalid(_))), "{to}");
        }
        assert!(matches!(
            ContentManifest::parse_unsigned(sample().replace("\"schema\":1", "\"schema\":2").as_bytes()),
            Err(ManifestError::Schema(2))
        ));
        assert!(safe_file_name("sodium-fabric-0.7.0+mc26.4.jar"));
        assert!(safe_file_name("console-1.0.jar") && safe_file_name("com10.jar"));
        assert!(own_host("https://skyblockultimate.com/a.jar") && own_host("https://DL.skyblockultimate.com/a.jar"));
        assert!(!own_host("https://notskyblockultimate.com/a.jar"));
        for bad in ["CON:.jar", "a/b.jar", "nul.jar", "NUL.x.jar", "com1.jar", "LPT9.jar", "aux.jar"] {
            assert!(!safe_file_name(bad), "{bad}");
        }
        for (from, to) in [
            ("\"id\":\"sbu-cosmetics\"", "\"id\":\"../cosmetics\""),
            ("\"id\":\"sbu-cosmetics\"", "\"id\":\"\""),
            ("https://dl.skyblockultimate.com/c.jar", "https://user@evil.example/c.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https://example.invalid:8443/c.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https://example.invalid\\\\@evil/c.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https://example.invalid/c d.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https:///c.jar"),
            // The player's token goes to our own servers only.
            ("https://dl.skyblockultimate.com/c.jar", "https://evil.example/c.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https://skyblockultimate.com.evil.example/c.jar"),
            ("https://dl.skyblockultimate.com/c.jar", "https://cdn.modrinth.com/c.jar"),
        ] {
            let text = sample().replacen(from, to, 1);
            assert!(matches!(ContentManifest::parse_unsigned(text.as_bytes()), Err(ManifestError::Invalid(_))), "{to}");
        }
    }

    #[test]
    fn the_last_good_manifest_is_used_while_the_server_is_down() {
        use crate::fetch::MemoryFetcher;
        const URL: &str = "https://example.invalid/launcher-stable.json";
        const SIG: &str = "https://example.invalid/launcher-stable.json.sig";
        let key = SigningKey::from_bytes(&[1; 32]);
        let keys = TrustedKeys::from_keys(vec![key.verifying_key()]);
        let dir = tempfile::tempdir().unwrap();
        let cache = dir.path().join("content").join("launcher-stable.json");
        let load = |f: &MemoryFetcher, last| ContentManifest::fetch_or_saved(f, URL, &cache, &keys, last);
        let text = sample();

        let down = MemoryFetcher::new().with_status(URL, 503, "");
        assert!(load(&down, 0).unwrap_err().contains("busy or down"), "nothing saved yet");
        let up = MemoryFetcher::new().with(URL, text.as_bytes()).with(SIG, signed(&key, &text));
        assert_eq!(load(&up, 0).unwrap().serial, 7);
        assert_eq!(load(&down, 7).unwrap().serial, 7);

        // A publish in progress: the new list is up, its signature not yet.
        let newer = text.replace("\"serial\":7", "\"serial\":8");
        let halfway = MemoryFetcher::new().with(URL, newer.as_bytes()).with(SIG, signed(&key, &text));
        assert_eq!(load(&halfway, 7).unwrap().serial, 7);

        let future = text.replace("\"schema\":1", "\"schema\":2");
        let future = MemoryFetcher::new().with(URL, future.as_bytes()).with(SIG, signed(&key, &future));
        assert!(load(&future, 7).unwrap_err().contains("too old"));
        // Also when it says things this launcher cannot read, like a new kind of access.
        let strange = text.replace("\"schema\":1", "\"schema\":2").replace("signed-in", "owner");
        assert!(strange.contains("owner"));
        let strange = MemoryFetcher::new().with(URL, strange.as_bytes()).with(SIG, signed(&key, &strange));
        assert!(load(&strange, 7).unwrap_err().contains("too old"));

        // An older signed list after a newer one was saved, while the install still says 7: refused.
        let nine = text.replace("\"serial\":7", "\"serial\":9");
        let up9 = MemoryFetcher::new().with(URL, nine.as_bytes()).with(SIG, signed(&key, &nine));
        assert_eq!(load(&up9, 7).unwrap().serial, 9);
        let old8 = MemoryFetcher::new().with(URL, newer.as_bytes()).with(SIG, signed(&key, &newer));
        let back = load(&old8, 7);
        assert_eq!(back.as_ref().map(|m| m.serial), Ok(9), "the saved newer list stays, the older one is not used");
        assert_eq!(load(&down, 7).unwrap().serial, 9, "and the saved copy was not overwritten");

        // The copy is trusted no more than a download.
        assert!(load(&down, 10).is_err(), "no way back to an older set");
        std::fs::write(&cache, text.replace("0.2.0.jar", "0.2.1.jar")).unwrap();
        assert!(load(&down, 7).is_err());
    }
}
