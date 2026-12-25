package io.github.maltenn.skyblockultimate.core.ui.board;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IslandLookTest {
    @Test
    void dungeonsShowTheLightSkull() {
        for (String island : new String[] {"dungeon", "dungeon_hub"}) {
            assertEquals("minecraft:skeleton_skull", IslandLook.of(island).item(), island);
        }
    }
}
