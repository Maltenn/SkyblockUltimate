package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Set;

/**
 * SkyHanni ClearTreeLogs.kt (debris states) and Skysoft ThrowingAxeTrees.kt (log variants).
 * The combined set needs live check on both islands.
 */
final class CleanTreesPlan {
    private static final Set<String> TREE_BLOCKS = Set.of(
            "minecraft:stripped_spruce_log", "minecraft:stripped_spruce_wood",
            "minecraft:mangrove_log", "minecraft:mangrove_wood",
            "minecraft:stripped_birch_log", "minecraft:stripped_birch_wood",
            "minecraft:stripped_mangrove_log", "minecraft:stripped_mangrove_wood",
            "minecraft:mangrove_leaves", "minecraft:azalea_leaves", "minecraft:oak_leaves");

    private CleanTreesPlan() {}

    static TreeDebris plan(String island, boolean debris, boolean runes, boolean ghosts, boolean trail) {
        return switch (Islands.id(island)) {
            case "galatea", "torrhus_canyon" -> new TreeDebris(debris, runes, TREE_BLOCKS,
                    ghosts, trail, AxeTrees.AXES);
            case "the_park" -> trail
                    ? new TreeDebris(false, false, Set.of(), false, true, AxeTrees.AXES) : TreeDebris.NONE;
            default -> TreeDebris.NONE;
        };
    }
}
