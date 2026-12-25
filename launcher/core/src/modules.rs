//! Which manifest entries go into an instance, and the boundary for closed modules.
//!
//! The boundary (docs/launcher.md §6):
//! - This open-source launcher never contains module code. It only downloads module jars listed in
//!   the signed manifest, checks their hash, and writes them to `mods/` before the game starts.
//! - A module is installed only as part of a **matching set**: every `requires` range must hold
//!   against the versions selected in the same manifest, or the module is left out with a reason.
//!   Inside the game the kernel refuses an add-on with the wrong API range too (architecture §9).
//! - Module downloads need an access token from our backend ([`ModuleAccess`]). Without one the
//!   free mod and performance set install normally and modules are listed as "needs sign-in".

use std::collections::{BTreeMap, BTreeSet};

use crate::manifest::{Access, ContentManifest, Kind, ManifestFile};

/// Gives the bearer token for `access: signed-in` downloads, if the player has one.
pub trait ModuleAccess {
    fn token(&self) -> Option<String>;
    /// Whether the backend says this player has Ultimate+ (`access: supporter`).
    fn supporter(&self) -> bool {
        false
    }
}

/// No backend session (the state until backend phase 1 and the sign-in approval exist).
pub struct NoAccess;
impl ModuleAccess for NoAccess {
    fn token(&self) -> Option<String> {
        None
    }
}

/// A fixed token (tests, and the app once the backend hands one out).
pub struct TokenAccess(pub String);
impl ModuleAccess for TokenAccess {
    fn token(&self) -> Option<String> {
        Some(self.0.clone())
    }
}

/// A token of a player with Ultimate+.
pub struct SupporterAccess(pub String);
impl ModuleAccess for SupporterAccess {
    fn token(&self) -> Option<String> {
        Some(self.0.clone())
    }
    fn supporter(&self) -> bool {
        true
    }
}

/// The player's choices for optional entries, by id. Missing ids use the entry's `default_on`.
#[derive(Debug, Clone, Default, serde::Serialize, serde::Deserialize)]
pub struct Choices {
    pub enabled: BTreeMap<String, bool>,
    /// Whether this target may receive closed modules at all (false for a plain mod-only install).
    #[serde(default = "yes")]
    pub modules: bool,
}

fn yes() -> bool {
    true
}

#[derive(Clone, PartialEq)]
pub struct Selected {
    pub file: ManifestFile,
    /// Bearer token for the download, for `access: signed-in` entries. Secret: not in Debug output.
    pub bearer: Option<String>,
}

impl std::fmt::Debug for Selected {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Selected")
            .field("file", &self.file)
            .field("bearer", &self.bearer.as_ref().map(|_| "<token>"))
            .finish()
    }
}

#[derive(Debug, Clone, PartialEq, Eq, serde::Serialize)]
#[serde(tag = "reason", rename_all = "kebab-case")]
pub enum Skipped {
    SwitchedOff { id: String },
    ModulesOff { id: String },
    NeedsSignIn { id: String },
    NeedsSupporter { id: String },
    Missing { id: String, needs: String },
    Incompatible { id: String, needs: String, requirement: String, found: Option<String> },
}

#[derive(Debug, thiserror::Error, PartialEq)]
pub enum SelectError {
    #[error("{id} needs {needs} {requirement}, but the manifest has {found:?}; the manifest is broken")]
    Broken { id: String, needs: String, requirement: String, found: Option<String> },
}

#[derive(Debug, Default)]
pub struct Selection {
    pub install: Vec<Selected>,
    pub skipped: Vec<Skipped>,
}

pub fn select(
    manifest: &ContentManifest,
    choices: &Choices,
    access: &dyn ModuleAccess,
) -> Result<Selection, SelectError> {
    let mut out = Selection::default();
    let token = access.token();
    let mut candidates: Vec<&ManifestFile> = Vec::new();
    for f in &manifest.files {
        let on = match f.kind {
            Kind::Mod | Kind::Dependency => true,
            Kind::Module | Kind::Performance => {
                if f.optional {
                    choices.enabled.get(&f.id).copied().unwrap_or(f.default_on)
                } else {
                    true
                }
            }
        };
        if !on {
            out.skipped.push(Skipped::SwitchedOff { id: f.id.clone() });
        } else if f.kind == Kind::Module && !choices.modules {
            out.skipped.push(Skipped::ModulesOff { id: f.id.clone() });
        } else if f.access != Access::Public && token.is_none() {
            out.skipped.push(Skipped::NeedsSignIn { id: f.id.clone() });
        } else if f.access == Access::Supporter && !access.supporter() {
            out.skipped.push(Skipped::NeedsSupporter { id: f.id.clone() });
        } else {
            candidates.push(f);
        }
    }

    // Drop modules whose requirements fail until nothing changes (a module may need another).
    loop {
        let versions: BTreeMap<&str, semver::Version> = candidates
            .iter()
            .filter_map(|f| semver::Version::parse(&f.version).ok().map(|v| (f.id.as_str(), v)))
            .collect();
        let present: BTreeSet<&str> = candidates.iter().map(|f| f.id.as_str()).collect();
        let mut dropped = BTreeSet::new();
        for f in &candidates {
            // Better without it than a game that does not start.
            if f.optional
                && let Some(missing) = f.needs.iter().find(|id| !present.contains(id.as_str()))
            {
                out.skipped.push(Skipped::Missing { id: f.id.clone(), needs: missing.clone() });
                dropped.insert(f.id.clone());
                continue;
            }
            for (dep, req) in &f.requires {
                let req_parsed = semver::VersionReq::parse(req).expect("validated");
                let found = versions.get(dep.as_str());
                if found.is_none_or(|v| !req_parsed.matches(v)) {
                    let found = found.map(ToString::to_string);
                    if f.kind == Kind::Module || f.kind == Kind::Performance {
                        out.skipped.push(Skipped::Incompatible {
                            id: f.id.clone(),
                            needs: dep.clone(),
                            requirement: req.clone(),
                            found,
                        });
                        dropped.insert(f.id.clone());
                        break;
                    }
                    return Err(SelectError::Broken {
                        id: f.id.clone(),
                        needs: dep.clone(),
                        requirement: req.clone(),
                        found,
                    });
                }
            }
        }
        if dropped.is_empty() {
            break;
        }
        candidates.retain(|f| !dropped.contains(&f.id));
    }

    out.install = candidates
        .into_iter()
        .map(|f| Selected { file: f.clone(), bearer: if f.access == Access::Public { None } else { token.clone() } })
        .collect();
    Ok(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn entry(id: &str, kind: Kind, version: &str, requires: &[(&str, &str)]) -> ManifestFile {
        ManifestFile {
            id: id.into(),
            kind,
            version: version.into(),
            file: format!("{id}-{version}.jar"),
            url: format!("https://example.invalid/{id}.jar"),
            size: 1,
            sha512: "0".repeat(128),
            license: "MIT".into(),
            optional: kind == Kind::Performance || kind == Kind::Module,
            default_on: id != "iris",
            access: if kind == Kind::Module { Access::SignedIn } else { Access::Public },
            requires: requires.iter().map(|(a, b)| (a.to_string(), b.to_string())).collect(),
            needs: vec![],
        }
    }

    fn manifest(files: Vec<ManifestFile>) -> ContentManifest {
        ContentManifest {
            schema: 1,
            channel: "stable".into(),
            serial: 1,
            published: String::new(),
            minecraft: "26.4".into(),
            fabric_loader: "0.20.1".into(),
            java: 25,
            files,
        }
    }

    fn ids(s: &Selection) -> Vec<&str> {
        s.install.iter().map(|x| x.file.id.as_str()).collect()
    }

    #[test]
    fn free_set_installs_without_sign_in() {
        let m = manifest(vec![
            entry("skyblockultimate", Kind::Mod, "0.2.0", &[]),
            entry("fabric-api", Kind::Dependency, "0.169.4", &[]),
            entry("sodium", Kind::Performance, "0.7.0", &[]),
            entry("iris", Kind::Performance, "1.9.0", &[("sodium", ">=0.7")]),
            entry("sbu-cosmetics", Kind::Module, "0.1.0", &[("skyblockultimate", "^0.2")]),
        ]);
        let s = select(&m, &Choices { modules: true, ..Default::default() }, &NoAccess).unwrap();
        assert_eq!(ids(&s), ["skyblockultimate", "fabric-api", "sodium"]);
        assert!(s.skipped.contains(&Skipped::SwitchedOff { id: "iris".into() }));
        assert!(s.skipped.contains(&Skipped::NeedsSignIn { id: "sbu-cosmetics".into() }));
    }

    #[test]
    fn modules_come_with_a_token_and_only_as_a_matching_set() {
        let m = manifest(vec![
            entry("skyblockultimate", Kind::Mod, "0.3.0", &[]),
            entry("sbu-cosmetics", Kind::Module, "0.1.0", &[("skyblockultimate", "^0.2")]),
            entry("sbu-guide", Kind::Module, "0.1.0", &[("skyblockultimate", "^0.3")]),
            entry("sbu-party", Kind::Module, "0.1.0", &[("sbu-cosmetics", "*")]),
        ]);
        let mut choices = Choices { modules: true, ..Default::default() };
        let s = select(&m, &choices, &TokenAccess("t".into())).unwrap();
        assert_eq!(ids(&s), ["skyblockultimate", "sbu-guide"]);
        assert_eq!(s.install[1].bearer.as_deref(), Some("t"));
        assert_eq!(s.install[0].bearer, None);
        let secret = select(&m, &choices, &TokenAccess("SECRET-BEARER".into())).unwrap();
        assert!(!format!("{:?}", secret.install).contains("SECRET-BEARER"), "the token stays out of Debug output");
        assert_eq!(s.skipped.len(), 2, "cosmetics incompatible, party loses its dependency: {:?}", s.skipped);

        choices.modules = false;
        let s = select(&m, &choices, &TokenAccess("t".into())).unwrap();
        assert_eq!(ids(&s), ["skyblockultimate"]);
    }

    #[test]
    fn supporter_modules_need_ultimate_plus() {
        let mut plus = entry("sbu-routes", Kind::Module, "0.1.0", &[]);
        plus.access = Access::Supporter;
        let m = manifest(vec![entry("skyblockultimate", Kind::Mod, "0.3.0", &[]), plus]);
        let choices = Choices { modules: true, ..Default::default() };
        let s = select(&m, &choices, &TokenAccess("t".into())).unwrap();
        assert_eq!(s.skipped, [Skipped::NeedsSupporter { id: "sbu-routes".into() }]);
        let s = select(&m, &choices, &SupporterAccess("t".into())).unwrap();
        assert_eq!(ids(&s), ["skyblockultimate", "sbu-routes"]);
        assert_eq!(s.install[1].bearer.as_deref(), Some("t"));
    }

    #[test]
    fn a_broken_core_requirement_is_an_error() {
        let m = manifest(vec![
            entry("skyblockultimate", Kind::Mod, "0.3.0", &[("fabric-api", ">=1.0")]),
            entry("fabric-api", Kind::Dependency, "0.169.4", &[]),
        ]);
        assert!(matches!(select(&m, &Choices::default(), &NoAccess), Err(SelectError::Broken { .. })));
    }

    #[test]
    fn a_performance_mod_stays_out_without_the_one_it_needs() {
        let mut iris = entry("iris", Kind::Performance, "1.9.0+mc26.4", &[]);
        iris.optional = true;
        iris.needs = vec!["sodium".into()];
        iris.default_on = true;
        let mut sodium = entry("sodium", Kind::Performance, "mc26.4-0.7.0-fabric", &[]);
        sodium.optional = true;
        sodium.default_on = true;
        let m = manifest(vec![entry("skyblockultimate", Kind::Mod, "0.1.0", &[]), sodium, iris]);
        let ids = |s: &Selection| s.install.iter().map(|x| x.file.id.clone()).collect::<Vec<_>>();
        let both = select(&m, &Choices::default(), &NoAccess).unwrap();
        assert_eq!(ids(&both), ["skyblockultimate", "sodium", "iris"]);
        let off = Choices { enabled: [("sodium".to_string(), false)].into(), modules: true };
        let one = select(&m, &off, &NoAccess).unwrap();
        assert_eq!(ids(&one), ["skyblockultimate"]);
        assert!(one.skipped.contains(&Skipped::Missing { id: "iris".into(), needs: "sodium".into() }));
    }
}
