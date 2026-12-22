package io.github.maltenn.skyblockultimate.core.collection;

import java.util.Locale;
import java.util.Map;

/**
 * Which picture stands for a drop in the collection log. Hypixel's item list has no runes, dyes,
 * pets or essences, so those get the game's own item that looks closest instead of an empty square.
 */
public final class LogIcons {
    private static final Map<String, String> DYES = Map.ofEntries(Map.entry("MATCHA", "lime"),
            Map.entry("BRICK_RED", "red"), Map.entry("CELESTE", "light_blue"), Map.entry("BYZANTIUM", "purple"),
            Map.entry("FLAME", "orange"), Map.entry("SANGRIA", "red"), Map.entry("NECRON", "orange"),
            Map.entry("BONE", "white"), Map.entry("CYCLAMEN", "magenta"), Map.entry("AQUAMARINE", "cyan"),
            Map.entry("CARMINE", "red"), Map.entry("MIDNIGHT", "blue"), Map.entry("ICEBERG", "light_blue"),
            Map.entry("DUNG", "brown"), Map.entry("PEARLESCENT", "pink"), Map.entry("MYTHOLOGICAL", "yellow"),
            Map.entry("CELADON", "green"), Map.entry("HOLLY", "green"), Map.entry("MANGO", "orange"));
    private static final Map<String, String> PETS = Map.ofEntries(Map.entry("SPIRIT", "vex"),
            Map.entry("GHOUL", "zombie"), Map.entry("BABY_YETI", "polar_bear"), Map.entry("MEGALODON", "dolphin"),
            Map.entry("SQUID", "squid"), Map.entry("BAL", "blaze"), Map.entry("SCATHA", "silverfish"),
            Map.entry("SLUG", "slime"), Map.entry("RAT", "rabbit"), Map.entry("ENDER_DRAGON", "ender_dragon"),
            Map.entry("ENDERMAN", "enderman"), Map.entry("TARANTULA", "spider"), Map.entry("MAGMA_CUBE", "magma_cube"),
            Map.entry("HOUND", "wolf"));
    private static final Map<String, String> OTHERS = Map.of("TENTACLE_DYE", "minecraft:purple_dye",
            "DREADWING_CREATURE", "minecraft:phantom_spawn_egg", "SKYBLOCK_RANDOM_SKILL_XP", "minecraft:experience_bottle",
            "KUUDRA_HOT_TIER_KEY", "minecraft:tripwire_hook");

    private LogIcons() {
    }

    /** The item to draw: a SkyBlock id, or a {@code minecraft:} one. Levels and tiers follow a semicolon in {@code id}. */
    public static String icon(String id, String name) {
        int semi = id.indexOf(';');
        String base = semi < 0 ? id : id.substring(0, semi);
        if (OTHERS.containsKey(base)) {
            return OTHERS.get(base);
        }
        if (base.startsWith("DYE_")) {
            return "minecraft:" + DYES.getOrDefault(base.substring(4), "white") + "_dye";
        }
        if (base.startsWith("ESSENCE_")) {
            return "minecraft:nether_star";
        }
        if (semi < 0) {
            return id;
        }
        if (name.startsWith("◆")) {
            return "minecraft:amethyst_shard";
        }
        if (name.toLowerCase(Locale.ROOT).endsWith(" pet")) {
            return PETS.containsKey(base) ? "minecraft:" + PETS.get(base) + "_spawn_egg" : "minecraft:bone";
        }
        return "ENCHANTED_BOOK";
    }
}
