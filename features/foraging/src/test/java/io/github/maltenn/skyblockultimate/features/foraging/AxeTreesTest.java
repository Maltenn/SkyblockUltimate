package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;

class AxeTreesTest {
    static SkyblockItem item(String id, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), 1, Optional.empty(), "AXE", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test void species() {
        for (String wood : List.of("oak", "spruce", "birch", "dark_oak", "jungle", "acacia")) {
            for (String suffix : List.of("_log", "_wood")) {
                String block = "minecraft:" + wood + suffix;
                assertEquals("park", AxeTrees.kind("foraging_1", block).orElseThrow());
                assertTrue(AxeTrees.kind("galatea", block).isEmpty());
            }
        }
        assertEquals("fig", AxeTrees.kind("foraging_2", "minecraft:stripped_spruce_log").orElseThrow());
        assertEquals("mangrove", AxeTrees.kind("galatea", "minecraft:mangrove_wood").orElseThrow());
        assertEquals("helix", AxeTrees.kind("foraging_3", "minecraft:stripped_birch_log").orElseThrow());
        assertFalse(AxeTrees.sameCut("minecraft:stripped_birch_log", "minecraft:stripped_mangrove_wood"));
        assertTrue(AxeTrees.sameCut("minecraft:stripped_birch_log", "minecraft:stripped_birch_wood"));
    }

    @Test void plantsAndTools() {
        for (String id : List.of("oak_leaves", "fern", "vine", "short_grass", "oak_sapling", "poppy",
                "glow_lichen", "hanging_roots", "mangrove_propagule")) assertTrue(AxeTrees.passable("minecraft:" + id));
        assertFalse(AxeTrees.passable("minecraft:stone"));
        assertTrue(AxeTrees.axe(item("HELIX_CHOPPER")));
        assertTrue(AxeTrees.axe(item("NEW", "Ability: Throwing Axe")));
        assertFalse(AxeTrees.axe(item("OTHER")));
    }
}
