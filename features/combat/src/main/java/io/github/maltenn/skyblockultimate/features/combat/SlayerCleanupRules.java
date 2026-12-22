package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.*;

final class SlayerCleanupRules {
    private static final String WITHER = "minecraft:entity.wither.spawn";
    static final Set<String> NEVER_QUIET = Set.of(WITHER, "minecraft:entity.experience_orb.pickup",
            "minecraft:entity.player.levelup", "minecraft:entity.generic.explode", "minecraft:entity.ender_dragon.growl");
    private static final String NOTES = "minecraft:block.note_block.";
    private static final Set<String> END = Set.of("minecraft:large_smoke", "minecraft:flame", "minecraft:witch");
    private static final Set<String> FIRE = Set.of("minecraft:flame", "minecraft:small_flame", "minecraft:smoke",
            "minecraft:large_smoke", "minecraft:lava", "minecraft:soul_fire_flame");

    private SlayerCleanupRules() {}

    static Set<String> particles(SlayerLevels line, boolean enderman, boolean blaze) {
        return switch (line) {
            case ENDERMAN -> enderman ? END : Set.of();
            case BLAZE -> blaze ? FIRE : Set.of();
            default -> Set.of();
        };
    }

    static Map<String, Integer> sounds(SlayerLevels line, String island, String mode, long seconds, boolean dedupe) {
        if (line == SlayerLevels.VAMPIRE) {
            return dedupe && Islands.id(island).equals("the_rift") ? Map.of(WITHER, 50) : Map.of();
        }
        if (mode.equals("keep")) return Map.of();
        int gap = mode.equals("thin") ? (int) seconds * 1000 : 0;
        Map<String, Integer> map = new HashMap<>();
        switch (line) {
            case ZOMBIE -> {
                add(map, gap, "entity.zombie.", "ambient", "hurt", "death", "step");
                add(map, gap, "entity.zombie_villager.", "ambient");
            }
            case ENDERMAN -> add(map, gap, "entity.enderman.", "ambient", "hurt", "scream", "stare");
            case WOLF -> add(map, gap, "entity.wolf.", "ambient", "death", "growl", "hurt", "pant", "shake", "whine", "step");
            case SPIDER -> {
                add(map, gap, "entity.spider.", "ambient", "death", "hurt", "step");
                add(map, gap, "entity.bat.", "hurt");
                add(map, gap, "entity.silverfish.", "hurt", "death", "ambient");
                add(map, gap, "entity.skeleton.", "ambient", "death", "hurt", "step");
            }
            case BLAZE -> {
                add(map, gap, "entity.blaze.", "burn", "ambient", "hurt");
                add(map, gap, "entity.", "ghast.shoot", "lightning_bolt.thunder", "lightning_bolt.impact");
                add(map, gap, "block.", "fire.ambient", "lava.pop");
            }
            default -> {}
        }
        return Map.copyOf(map);
    }

    static void add(Map<String, Integer> map, int gap, String prefix, String... suffixes) {
        for (String suffix : suffixes) {
            String id = "minecraft:" + prefix + suffix;
            if (!NEVER_QUIET.contains(id) && !id.startsWith(NOTES)) map.put(id, gap);
        }
    }
}
