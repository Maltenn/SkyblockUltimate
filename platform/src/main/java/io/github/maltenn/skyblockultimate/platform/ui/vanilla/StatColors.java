package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import java.util.Map;

/**
 * The colour Hypixel's own stat menu gives each statistic, as the game's colour code. Item lore
 * prints every value in red or green; on our card a value has the colour of its statistic.
 */
final class StatColors {
    private static final Map<String, Integer> CODES = Map.ofEntries(
            Map.entry("Damage", 0xC), Map.entry("Health", 0xC), Map.entry("Strength", 0xC), Map.entry("Ferocity", 0xC),
            Map.entry("Ability Damage", 0xC), Map.entry("Health Regen", 0xC), Map.entry("Vitality", 0x4),
            Map.entry("Defense", 0xA), Map.entry("True Defense", 0xF), Map.entry("Mending", 0xA),
            Map.entry("Speed", 0xF), Map.entry("Intelligence", 0xB), Map.entry("Crit Chance", 0x9),
            Map.entry("Crit Damage", 0x9), Map.entry("Bonus Attack Speed", 0xE), Map.entry("Attack Speed", 0xE),
            Map.entry("Swing Range", 0xE), Map.entry("Magic Find", 0xB), Map.entry("Pet Luck", 0xD),
            Map.entry("Pet Growth", 0xD), // Pet Luck until patch 0.28; colour: SkyHanni SkyblockStat.kt
            Map.entry("Sea Creature Chance", 0x3), Map.entry("Fishing Speed", 0xB), Map.entry("Pristine", 0x5),
            Map.entry("Mining Speed", 0x6), Map.entry("Mining Fortune", 0x6), Map.entry("Farming Fortune", 0x6),
            Map.entry("Foraging Fortune", 0x6), Map.entry("Bonus Pest Chance", 0x2));

    private StatColors() {
    }

    /** The code (0 to 15), or -1 to keep the colour of the lore. */
    static int code(String stat) {
        Integer code = CODES.get(stat);
        if (code != null) {
            return code;
        }
        return stat.endsWith(" Fortune") ? 0x6 : stat.endsWith(" Wisdom") ? 0x3 : -1;
    }
}
