package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.HashMap;
import java.util.Map;

/** Source dyes from Skyblocker's GalateaGlowAdder and TorrhusCanyonGlowAdder. */
final class ShulkerColorPlan {
    private ShulkerColorPlan() {}

    static Map<String, String> plan(String island, String leaf, String sun) {
        return switch (Islands.id(island)) {
            case "galatea" -> replace(leaf, "green");
            case "torrhus_canyon" -> replace(sun, "yellow", "orange", "brown");
            default -> Map.of();
        };
    }

    private static Map<String, String> replace(String target, String... sources) {
        if ("off".equals(target)) return Map.of();
        Map<String, String> dyes = new HashMap<>();
        for (String source : sources) {
            if (!source.equals(target)) dyes.put(source, target);
        }
        return Map.copyOf(dyes);
    }
}
