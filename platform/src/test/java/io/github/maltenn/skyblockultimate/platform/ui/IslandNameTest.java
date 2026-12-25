package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IslandNameTest {
    /** The pause menu gets the mode Hypixel sends, which said "Combat 3" on The End. */
    @Test
    void thePauseMenuNamesTheIslandAsPlayersKnowIt() {
        assertEquals("The End", VanillaMenus.islandName("combat_3"));
        assertEquals("Private Island", VanillaMenus.islandName("dynamic"));
        assertEquals("Dwarven Mines", VanillaMenus.islandName("mining_3"));
        assertEquals("Spider's Den", VanillaMenus.islandName("combat_1"));
        assertEquals("Jerry's Workshop", VanillaMenus.islandName("winter"));
        assertEquals("Garden", VanillaMenus.islandName("garden"));
        assertEquals("Crystal Hollows", VanillaMenus.islandName("crystal_hollows"));
    }
}
