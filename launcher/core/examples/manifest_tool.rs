//! Content manifest helper (docs/launcher.md §5).
//!
//!   cargo run -p sbu-launcher-core --example manifest_tool -- keygen <private-key-out>
//!   cargo run -p sbu-launcher-core --example manifest_tool -- sign <manifest.json> <private-key-file>
//!   cargo run -p sbu-launcher-core --example manifest_tool -- dev <out.json> <jar>...
//!
//! `keygen` prints the public key line for `launcher/app/keys/content-keys.txt`; keep the private
//! key out of every repository (a CI secret plus the written backup, docs/client.md §4.7).
//! `dev` writes an unsigned manifest with `file://` URLs for local testing with
//! `SBU_DEV_MANIFEST=<out.json>` in a debug build of the launcher.

use std::path::Path;

use base64::Engine;
use base64::engine::general_purpose::STANDARD as B64;
use ed25519_dalek::{Signer, SigningKey};
use sbu_launcher_core::hash::sha512_hex;
use sbu_launcher_core::manifest::{Access, ContentManifest, Kind, ManifestFile, SCHEMA};

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let result = match args.first().map(String::as_str) {
        Some("keygen") if args.len() == 2 => keygen(&args[1]),
        Some("sign") if args.len() == 3 => sign(&args[1], &args[2]),
        Some("dev") if args.len() >= 3 => dev(&args[1], &args[2..]),
        _ => Err("usage: keygen <out> | sign <manifest> <key> | dev <out> <jar>...".into()),
    };
    if let Err(e) = result {
        eprintln!("{e}");
        std::process::exit(1);
    }
}

fn keygen(out: &str) -> Result<(), String> {
    if Path::new(out).exists() {
        return Err(format!("{out} exists; refusing to overwrite a key"));
    }
    let mut seed = [0u8; 32];
    getrandom::fill(&mut seed).map_err(|e| e.to_string())?;
    let key = SigningKey::from_bytes(&seed);
    std::fs::write(out, B64.encode(seed)).map_err(|e| e.to_string())?;
    println!("{}", B64.encode(key.verifying_key().to_bytes()));
    Ok(())
}

fn sign(manifest: &str, key_file: &str) -> Result<(), String> {
    let bytes = std::fs::read(manifest).map_err(|e| e.to_string())?;
    ContentManifest::parse_unsigned(&bytes).map_err(|e| format!("not a valid manifest: {e}"))?;
    if bytes.windows(7).any(|w| w == b"file://") {
        return Err("a signed manifest may not contain file:// URLs".into());
    }
    let seed: [u8; 32] = B64
        .decode(std::fs::read_to_string(key_file).map_err(|e| e.to_string())?.trim())
        .map_err(|e| e.to_string())?
        .try_into()
        .map_err(|_| "key is not 32 bytes".to_string())?;
    let sig = SigningKey::from_bytes(&seed).sign(&bytes);
    std::fs::write(format!("{manifest}.sig"), B64.encode(sig.to_bytes())).map_err(|e| e.to_string())?;
    Ok(())
}

fn dev(out: &str, jars: &[String]) -> Result<(), String> {
    let mut files = Vec::new();
    for jar in jars {
        let path = std::fs::canonicalize(jar).map_err(|e| format!("{jar}: {e}"))?;
        let bytes = std::fs::read(&path).map_err(|e| e.to_string())?;
        let name = path.file_name().unwrap().to_string_lossy().to_string();
        let lower = name.to_ascii_lowercase();
        let id = id_of(&lower);
        let kind = if id == "skyblockultimate" {
            Kind::Mod
        } else if id == "fabric-api" || id == "hypixel-mod-api" {
            Kind::Dependency
        } else if id.starts_with("sbu-") {
            Kind::Module
        } else {
            Kind::Performance
        };
        let url = dev_url(&path.to_string_lossy());
        files.push(ManifestFile {
            id,
            kind,
            version: "0.0.0-dev".into(),
            file: name,
            url,
            size: bytes.len() as u64,
            sha512: sha512_hex(&bytes),
            license: "NOASSERTION".into(),
            optional: kind == Kind::Performance,
            default_on: true,
            access: if kind == Kind::Module { Access::SignedIn } else { Access::Public },
            requires: Default::default(),
            needs: Default::default(),
        });
    }
    let manifest = ContentManifest {
        schema: SCHEMA,
        channel: "dev".into(),
        serial: 0,
        published: "dev".into(),
        minecraft: sbu_launcher_core::MINECRAFT_VERSION.into(),
        fabric_loader: sbu_launcher_core::FABRIC_LOADER_VERSION.into(),
        java: sbu_launcher_core::JAVA_MAJOR,
        files,
    };
    let text = serde_json::to_vec_pretty(&manifest).unwrap();
    ContentManifest::parse_unsigned(&text).map_err(|e| e.to_string())?;
    std::fs::write(out, text).map_err(|e| e.to_string())
}

/// `sodium-fabric-0.7.0+mc26.4.jar` → `sodium-fabric`.
/// `file:///` URL for a canonical path. Windows canonical paths start with `\\?\`, which the
/// launcher's dev reader cannot open, so that prefix is dropped.
fn dev_url(path: &str) -> String {
    let path = path.strip_prefix(r"\\?\").unwrap_or(path);
    format!("file:///{}", path.replace('\\', "/").trim_start_matches('/'))
}

fn id_of(file: &str) -> String {
    let stem = file.trim_end_matches(".jar");
    let mut parts = Vec::new();
    for part in stem.split('-') {
        if part.chars().next().is_some_and(|c| c.is_ascii_digit()) {
            break;
        }
        parts.push(part);
    }
    if parts.is_empty() { stem.to_string() } else { parts.join("-") }
}

#[cfg(test)]
mod tests {
    use super::dev_url;

    #[test]
    fn dev_urls_open_on_windows_and_unix() {
        assert_eq!(dev_url(r"\\?\G:\Sbu\mods\a.jar"), "file:///G:/Sbu/mods/a.jar");
        assert_eq!(dev_url("/home/me/a.jar"), "file:///home/me/a.jar");
    }
}
