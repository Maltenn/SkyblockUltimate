package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class SparkTextures {
    // OBSERVED: SkyHanni ThunderSparksHighlight.kt, SkyHanni-REPO constants/Skulls.json THUNDER_SPARK.
    static final Set<String> KNOWN = Set.of("7b3328d3e9d710420322555b17239307f12270adf81bf63afc50faa04b5c06e1");

    private SparkTextures() {}

    static Set<String> of(String extra) {
        if (extra.isBlank()) return KNOWN;
        var textures = new HashSet<>(KNOWN);
        for (String hash : extra.split(",")) {
            if (!hash.isBlank()) textures.add(hash.strip().toLowerCase(Locale.ROOT));
        }
        return Set.copyOf(textures);
    }
}
