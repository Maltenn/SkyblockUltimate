package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Map;
import java.util.Set;

/**
 * Skins of player heads that tell what an armour stand is, as the hash in the skin's address.
 *
 * <p>From SkyHanni-REPO (https://github.com/SkyHanniStudios/SkyHanni-REPO), constants/Skulls.json, commit
 * cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9, MIT License, Copyright (c) 2022 hannibal2; full notice in
 * data/combat/head_skins.LICENSE.txt. Changed: eight entries taken, each decoded from its base64 text to the hash.
 * Skyblocker's HeadTextures.java has the same Nukekubi skin and none of the others. Not checked live by us.
 */
final class HeadSkins {
    /** MOB_NUKEKUBI */
    static final Set<String> NUKEKUBI = Set.of("eb07594e2df273921a77c101d0bfdfa1115abed5b9b2029eb496ceba9bdbb4b3");
    /** FLARE_WARNING, FLARE_ALERT, FLARE_SOS */
    static final Map<String, DeployableKind> FLARES = Map.of(
            "22e2bf6c1ec330247927ba63479e5872ac66b06903c86c82b52dac9f1c971458", DeployableKind.WARNING,
            "9d2bf9864720d87fd06b84efa80b795c48ed539b16523c3b1f1990b40c003f6b", DeployableKind.ALERT,
            "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b", DeployableKind.SOS);
    /** SUMMONING_SOUL */
    static final Set<String> SOUL = Set.of("5af4035ec0dc1691778d5e95840170227eb9e3e2943bea853929ce923c5989ad");

    /** BLOOD_ICHOR */
    static final String ICHOR = "c0340923a6de4825a176813d133503eff186db0896e32b6704928c2a2bf68422";
    /** KILLER_SPRING */
    static final String SPRING = "77f7a7bc8ac86f23ca7bf98afeb76960227e1832fe209a3026f6ceb8bde74f54";
    static final Set<String> VAMPIRE = Set.of(ICHOR, SPRING);

    /** HEAVY_PEARL */
    static final Set<String> HEAVY_PEARL = Set.of("2dbd4e5d3d9c05a036fb62e6e70faf9e6f98d294f9d006781c144c9f15b87715");

    private HeadSkins() {}

    /** Whether we know what this skin is, so that nobody has to guess about it. */
    static boolean known(String texture) {
        return NUKEKUBI.contains(texture) || SOUL.contains(texture) || VAMPIRE.contains(texture) || FLARES.containsKey(texture)
                || HEAVY_PEARL.contains(texture);
    }
}
