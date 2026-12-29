package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashSet;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;

final class RareRewardList {
    static final String DEFAULTS = String.join(", ",
            "Recombobulator 3000", // F1 onward
            "Spirit Mask", // F4
            "Shadow Fury", // F5
            "Giant's Sword", // F6
            "Necron's Handle", "Shadow Warp", "Wither Shield", "Implosion", "Necron Dye", // F7
            "Master Skull - Tier 5", "Enchanted Book (Giant Killer VII)", // Master Mode
            "First Master Star", "Second Master Star", "Third Master Star", "Fourth Master Star", // M3-M6
            "Fifth Master Star", "Dark Claymore", "Shiny Necron's Handle"); // M7

    /** Worth reading about when somebody else gets one. */
    static final RareRewardList GREAT = new RareRewardList("Necron's Handle, Shadow Warp, Wither Shield, Implosion, Necron Dye, "
            + "Fifth Master Star, Dark Claymore, Giant's Sword");

    private final Set<String> names = new HashSet<>();

    RareRewardList(String items) {
        for (String item : items.split(",")) {
            if (!item.isBlank()) names.add(key(item));
        }
    }

    private static String key(String name) {
        String lower = name.strip().toLowerCase(Locale.ROOT);
        return lower.startsWith("shiny ") ? lower.substring(6) : lower;
    }

    // Only plain lines need this check. A server flag always qualifies.
    boolean rare(String name, OptionalDouble value, long minValue) {
        return names.contains(key(name)) || minValue > 0 && value.orElse(0) >= minValue;
    }
}
