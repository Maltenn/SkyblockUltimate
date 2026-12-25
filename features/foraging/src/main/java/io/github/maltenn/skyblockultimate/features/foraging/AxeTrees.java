package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.*;

final class AxeTrees {
    private AxeTrees() {}

    static final Set<String> AXES = Set.of("JUNGLE_AXE", "TREECAPITATOR_AXE", "FIG_AXE", "FIGSTONE_AXE",
            "DECENT_AXE", "SERIOUSLY_DAMAGED_AXE", "HELIX_CHOPPER");
    /** Axes that only chop. Source: Skyblocker SweepOverlay.java (LGPL-3.0-or-later). */
    static final Set<String> CHOPPERS = Set.of("ROOKIE_AXE", "PROMISING_AXE", "SWEET_AXE", "EFFICIENT_AXE");
    private record Wood(String island, String kind, String species) {}
    private static final Map<String, Wood> WOODS = new HashMap<>();
    static {
        add("the_park", "park", "oak", "spruce", "birch", "jungle", "acacia", "dark_oak");
        add("galatea", "fig", "stripped_spruce");
        add("galatea", "mangrove", "mangrove");
        add("torrhus_canyon", "helix", "stripped_birch", "stripped_mangrove");
    }
    static final Set<String> LOGS = Set.copyOf(WOODS.keySet());

    private static void add(String island, String kind, String... names) {
        for (String name : names) {
            var wood = new Wood(island, kind, name);
            WOODS.put("minecraft:" + name + "_log", wood);
            WOODS.put("minecraft:" + name + "_wood", wood);
        }
    }

    static boolean axe(SkyblockItem item) {
        return AXES.contains(item.id()) || item.lore().stream().anyMatch(line ->
                AxePatterns.ABILITY.compiled().matcher(line).matches());
    }

    static Optional<String> kind(String island, String block) {
        return Optional.ofNullable(WOODS.get(block)).filter(w -> w.island.equals(Islands.id(island))
                || w.species.equals("oak") && Islands.id(island).equals("hub")).map(Wood::kind);
    }

    static boolean sameCut(String a, String b) {
        Wood first = WOODS.get(a), second = WOODS.get(b);
        return first != null && second != null && first.kind.equals(second.kind)
                && (!first.kind.equals("helix") || first.species.equals(second.species));
    }

    static String curve(String kind) {
        return kind.equals("park") ? "oak" : kind;
    }

    private static final Set<String> PLANTS = Set.of("grass", "short_grass", "tall_grass", "fern", "large_fern",
            "vine", "cave_vines", "cave_vines_plant", "glow_lichen", "hanging_roots", "mangrove_propagule",
            "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower",
            "lily_of_the_valley", "sunflower", "lilac", "rose_bush", "peony", "torchflower", "wither_rose");

    static boolean passable(String id) {
        return id.endsWith("_leaves") || id.endsWith("_sapling") || id.endsWith("_tulip")
                || id.startsWith("minecraft:") && PLANTS.contains(id.substring(10));
    }
}
