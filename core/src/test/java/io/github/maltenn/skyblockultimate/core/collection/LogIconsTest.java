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
    void whatTheListLeavesOutKeepsItsOwnPicture() {
        assertEquals("SNAKE_RUNE", LogIcons.icon("SNAKE_RUNE;1", "◆ Snake Rune I"));
        assertEquals("DYE_MATCHA", LogIcons.icon("DYE_MATCHA", "Matcha Dye"));
        assertEquals("PET:SPIRIT", LogIcons.icon("SPIRIT;4", "Legendary Spirit Pet"));
        assertEquals("minecraft:bone", LogIcons.icon("NEW_PET;4", "Legendary New Pet"));
        assertEquals("ESSENCE_WITHER", LogIcons.icon("ESSENCE_WITHER", "Wither Essence"));
    }
}
