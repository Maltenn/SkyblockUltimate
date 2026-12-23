//! Core of the Skyblock Ultimate launcher: everything that is not UI.
//!
//! Design: `docs/launcher.md`. The Tauri app (`launcher/app`) is a thin shell over this crate, so
//! every rule here is tested without a window, a network or a Minecraft account.
//!
//! - [`manifest`]: the signed content manifest (which mod, module and performance jars to install).
//! - [`instance`]: installs a manifest's files into a game directory, touching only files it owns.
//! - [`targets`]: where an instance lives (our own, the official launcher's profile, Prism).
//! - [`modules`]: the boundary for closed add-on modules.
//! - [`auth`]: Microsoft sign-in behind [`auth::AccountProvider`], with an offline dev stub.
//! - [`launch`]: Mojang and Fabric version files to a Java command line.
//! - [`mojang`]: own mode downloads (client jar, libraries, assets, Java runtime).
//! - [`crash`]: what went wrong when the game stopped, and which mod to blame.
//! - [`files`]: whole files or none, and the lock that says the game is running.
//! - [`fetch`]: the network seam; tests use [`fetch::MemoryFetcher`].

pub mod auth;
pub mod crash;
pub mod fetch;
pub mod files;
pub mod hash;
pub mod instance;
pub mod launch;
pub mod manifest;
pub mod modules;
pub mod mojang;
pub mod style;
pub mod targets;

/// The Minecraft version this launcher build installs by default.
pub const MINECRAFT_VERSION: &str = "26.4";
/// The Fabric Loader version matching the mod build (`gradle.properties`, `loader_version`).
pub const FABRIC_LOADER_VERSION: &str = "0.20.1";
/// Java major version Minecraft 26.4 needs (Mojang runtime `java-runtime-epsilon`).
pub const JAVA_MAJOR: u32 = 25;
