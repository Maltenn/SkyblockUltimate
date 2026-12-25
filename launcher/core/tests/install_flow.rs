//! End to end without a network: signed manifest → selection → Prism instance → mods folder.

use base64::Engine;
use ed25519_dalek::{Signer, SigningKey};
use sbu_launcher_core::fetch::MemoryFetcher;
use sbu_launcher_core::hash::sha512_hex;
use sbu_launcher_core::instance::GameDir;
use sbu_launcher_core::manifest::{ContentManifest, TrustedKeys};
use sbu_launcher_core::modules::{Choices, NoAccess, Skipped, select};
use sbu_launcher_core::targets::install_prism_instance;

#[test]
fn signed_manifest_into_a_prism_instance() {
    let jar = |s: &str| s.as_bytes().to_vec();
    let entry = |id: &str, kind: &str, body: &[u8], extra: &str| {
        // Closed modules come from our own servers only (the manifest refuses any other host).
        let host = if extra.contains("access") { "dl.skyblockultimate.com" } else { "example.invalid" };
        format!(
            r#"{{"id":"{id}","kind":"{kind}","version":"1.0.0","file":"{id}-1.0.0.jar","url":"https://{host}/{id}.jar","size":{},"sha512":"{}","license":"MIT"{extra}}}"#,
            body.len(),
            sha512_hex(body)
        )
    };
    let text = format!(
        r#"{{"schema":1,"channel":"stable","serial":1,"published":"2026-12-14T00:00:00Z","minecraft":"26.4","fabricLoader":"0.20.1","java":25,"files":[{},{},{},{}]}}"#,
        entry("skyblockultimate", "mod", &jar("mod"), ""),
        entry("fabric-api", "dependency", &jar("api"), ""),
        entry("sodium", "performance", &jar("sodium"), r#","optional":true"#),
        entry("sbu-cosmetics", "module", &jar("closed"), r#","optional":true,"access":"signed-in""#),
    );
    let key = SigningKey::from_bytes(&[5; 32]);
    let sig = base64::engine::general_purpose::STANDARD.encode(key.sign(text.as_bytes()).to_bytes());
    let keys = TrustedKeys::from_keys(vec![key.verifying_key()]);
    let manifest = ContentManifest::verify_and_parse(text.as_bytes(), &sig, &keys, 0).unwrap();

    let selection = select(&manifest, &Choices { modules: true, ..Default::default() }, &NoAccess).unwrap();
    assert_eq!(selection.skipped, [Skipped::NeedsSignIn { id: "sbu-cosmetics".into() }]);

    let prism = tempfile::tempdir().unwrap();
    let game_dir = install_prism_instance(prism.path(), &manifest.minecraft, &manifest.fabric_loader).unwrap();
    let fetcher = MemoryFetcher::new()
        .with("https://example.invalid/skyblockultimate.jar", jar("mod"))
        .with("https://example.invalid/fabric-api.jar", jar("api"))
        .with("https://example.invalid/sodium.jar", jar("sodium"));
    let game = GameDir::new(&game_dir);
    let managed = game.apply(&game.plan(&selection, manifest.serial).unwrap(), &fetcher, &mut |_, _| {}).unwrap();
    assert_eq!(managed.files.len(), 3);
    assert!(game_dir.join("mods/sodium-1.0.0.jar").is_file());
    assert!(fetcher.requested().iter().all(|r| !r.url().contains("sbu-cosmetics")));
}
