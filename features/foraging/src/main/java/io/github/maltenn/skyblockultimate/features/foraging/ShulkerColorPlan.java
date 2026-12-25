package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Source dyes from Skyblocker's GalateaGlowAdder and TorrhusCanyonGlowAdder. */
final class ShulkerColorPlan {
    private ShulkerColorPlan() {}

    private static final List<String> LEAF = List.of("green"), SUN = List.of("yellow", "orange", "brown");

    static Map<String, String> plan(String island, String leaf, String sun, String others) {
        return switch (Islands.id(island)) {
            case "galatea" -> replace(leaf, LEAF, others);
            case "torrhus_canyon" -> replace(sun, SUN, others);
            default -> Map.of();
        };
    }

    private static Map<String, String> replace(String target, List<String> sources, String others) {
        Map<String, String> dyes = new HashMap<>();
        for (String source : ShulkerLooks.DYES) {
            String to = sources.contains(source) ? target : others;
            if (!"off".equals(to) && !source.equals(to)) dyes.put(source, to);
        }
        return Map.copyOf(dyes);
    }
}
