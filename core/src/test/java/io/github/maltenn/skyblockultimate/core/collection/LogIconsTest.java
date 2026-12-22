package io.github.maltenn.skyblockultimate.core.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LogIconsTest {
    @Test
    void itemsHypixelListsKeepTheirOwnPicture() {
        assertEquals("BEHEADED_HORROR", LogIcons.icon("BEHEADED_HORROR", "Beheaded Horror"));
        assertEquals("ENCHANTED_BOOK", LogIcons.icon("SMITE;7", "Smite VII"));
    }

    @Test
    void theRestGetTheClosestGameItem() {
        assertEquals("minecraft:amethyst_shard", LogIcons.icon("SNAKE_RUNE;1", "◆ Snake Rune I"));
        assertEquals("minecraft:lime_dye", LogIcons.icon("DYE_MATCHA", "Matcha Dye"));
        assertEquals("minecraft:vex_spawn_egg", LogIcons.icon("SPIRIT;4", "Legendary Spirit Pet"));
        assertEquals("minecraft:bone", LogIcons.icon("NEW_PET;4", "Legendary New Pet"));
        assertEquals("minecraft:nether_star", LogIcons.icon("ESSENCE_WITHER", "Wither Essence"));
    }
}
