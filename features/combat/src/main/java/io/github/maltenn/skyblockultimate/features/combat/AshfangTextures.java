package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class AshfangTextures {
    // OBSERVED: SkyHanni AshfangHighlights.kt, SkyHanni-REPO constants/Skulls.json ASHFANG_BLAZING_SOUL / ASHFANG_GRAVITY_ORB.
    static final Set<String> KNOWN_SOUL = Set.of("8287b397daf9516a0bd76f5f1b7bf979515df3d5d833e0635fa68b37ee082212");
    static final Set<String> KNOWN_ORB = Set.of("6de3564d5f2056a7e17e96419218b4213848a2f4d2b5fe035b7460c986e6f48c");

    private AshfangTextures() {}

    static Set<String> with(Set<String> known, String extra) {
        if (extra.isBlank()) return known;
        var hashes = new HashSet<>(known);
        for (String token : extra.split(",")) {
            if (!token.isBlank()) hashes.add(token.strip().toLowerCase(Locale.ROOT));
        }
        return Set.copyOf(hashes);
    }
}
