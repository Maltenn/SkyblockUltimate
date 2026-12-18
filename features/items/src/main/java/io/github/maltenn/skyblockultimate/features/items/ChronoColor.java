package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;

enum ChronoColor {
    RED, ORANGE, YELLOW, LIME, GREEN, CYAN, LIGHT_BLUE, BLUE, PURPLE, PINK;

    private static final Map<String, ChronoColor> IDS = new HashMap<>();
    static {
        for (var color : values()) {
            IDS.put(color.iconId(), color);
            IDS.put(color.base + "_stained_glass", color);
        }
    }

    private final String base = "minecraft:" + name().toLowerCase(Locale.ROOT);

    static Optional<ChronoColor> of(String itemId) { return Optional.ofNullable(IDS.get(itemId)); }
    static boolean terracotta(String itemId) { return IDS.containsKey(itemId) && itemId.endsWith("_terracotta"); }
    String label() { return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT).replace('_', ' '); }
    String iconId() { return base + "_terracotta"; }
}
