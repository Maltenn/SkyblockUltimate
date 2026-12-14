//! Tokens in the operating system's keychain (Windows Credential Manager, macOS Keychain, Secret
//! Service on Linux) through [`SecretStore`]. Only the Microsoft refresh token is kept; the
//! Minecraft token is fetched again from it at start. Nothing secret is written to a file.

use sbu_launcher_core::auth::SecretStore;

const SERVICE: &str = "io.github.maltenn.skyblockultimate.launcher";

pub struct Keychain;

impl SecretStore for Keychain {
    fn get(&self, key: &str) -> Option<String> {
        keyring::Entry::new(SERVICE, key).ok()?.get_password().ok()
    }
    fn set(&self, key: &str, value: &str) -> Result<(), String> {
        keyring::Entry::new(SERVICE, key).and_then(|e| e.set_password(value)).map_err(|e| e.to_string())
    }
    fn delete(&self, key: &str) -> Result<(), String> {
        match keyring::Entry::new(SERVICE, key).and_then(|e| e.delete_credential()) {
            Ok(()) | Err(keyring::Error::NoEntry) => Ok(()),
            Err(e) => Err(e.to_string()),
        }
    }
}
