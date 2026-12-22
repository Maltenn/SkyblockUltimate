package io.github.maltenn.skyblockultimate.features.world;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class SpadeMusic {
    private SpadeMusic() {}

    // SoundEvents in Minecraft 26.4. Recheck both lists on every Minecraft upgrade.
    private static final Set<String> MUSIC = Set.of(
            "minecraft:music.creative",
            "minecraft:music.credits",
            "minecraft:music.dragon",
            "minecraft:music.end",
            "minecraft:music.game",
            "minecraft:music.menu",
            "minecraft:music.under_water",
            "minecraft:music.nether.basalt_deltas",
            "minecraft:music.nether.crimson_forest",
            "minecraft:music.nether.nether_wastes",
            "minecraft:music.nether.soul_sand_valley",
            "minecraft:music.nether.warped_forest",
            "minecraft:music.overworld.badlands",
            "minecraft:music.overworld.bamboo_jungle",
            "minecraft:music.overworld.cherry_grove",
            "minecraft:music.overworld.deep_dark",
            "minecraft:music.overworld.desert",
            "minecraft:music.overworld.dripstone_caves",
            "minecraft:music.overworld.flower_forest",
            "minecraft:music.overworld.forest",
            "minecraft:music.overworld.frozen_peaks",
            "minecraft:music.overworld.grove",
            "minecraft:music.overworld.jagged_peaks",
            "minecraft:music.overworld.jungle",
            "minecraft:music.overworld.lush_caves",
            "minecraft:music.overworld.meadow",
            "minecraft:music.overworld.old_growth_taiga",
            "minecraft:music.overworld.snowy_slopes",
            "minecraft:music.overworld.sparse_jungle",
            "minecraft:music.overworld.stony_peaks",
            "minecraft:music.overworld.sulfur_caves",
            "minecraft:music.overworld.swamp");
    private static final Set<String> DISCS = Set.of(
            "minecraft:music_disc.5",
            "minecraft:music_disc.11",
            "minecraft:music_disc.13",
            "minecraft:music_disc.blocks",
            "minecraft:music_disc.bounce",
            "minecraft:music_disc.cat",
            "minecraft:music_disc.chirp",
            "minecraft:music_disc.creator",
            "minecraft:music_disc.creator_music_box",
            "minecraft:music_disc.far",
            "minecraft:music_disc.flurry",
            "minecraft:music_disc.lava_chicken",
            "minecraft:music_disc.mall",
            "minecraft:music_disc.mellohi",
            "minecraft:music_disc.otherside",
            "minecraft:music_disc.pigstep",
            "minecraft:music_disc.precipice",
            "minecraft:music_disc.relic",
            "minecraft:music_disc.stal",
            "minecraft:music_disc.strad",
            "minecraft:music_disc.tears",
            "minecraft:music_disc.wait",
            "minecraft:music_disc.ward");

    private static final Map<String, Integer> TRACKS = mute(MUSIC, Map.of());
    private static final Map<String, Integer> ALL = mute(DISCS, TRACKS);

    private static Map<String, Integer> mute(Set<String> ids, Map<String, Integer> base) {
        var gaps = new HashMap<>(base);
        ids.forEach(id -> gaps.put(id, 0));
        return Map.copyOf(gaps);
    }

    static Map<String, Integer> rules(boolean discs) {
        return discs ? ALL : TRACKS;
    }
}
