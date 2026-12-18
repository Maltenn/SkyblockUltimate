package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;

class CardKeyTest {
    static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:book", Optional.empty(), 1, name, List.of(lore));
    }

    @Test void identity() {
        for (String name : SuperpairsPatterns.HIDDEN.examples()) assertTrue(CardKey.of(item(1, name)).isEmpty());
        assertTrue(CardKey.of(item(1, "")).isEmpty());
        var book = CardKey.of(item(1, "Enchanted Book", "Smite VII")).orElseThrow();
        assertEquals(book, CardKey.of(item(2, "Enchanted Book", "", "Smite VII", "Click a second button!")).orElseThrow());
        assertNotEquals(book, CardKey.of(item(2, "Enchanted Book", "Smite VI")).orElseThrow());
        assertEquals("Smite VII", book.label());
        assertEquals("Smite VI", CardKey.of(item(1, "Enchanted Book", "Other", "Smite VI")).orElseThrow().label());
        var guardian = CardKey.of(item(1, "[Lvl 1] Guardian", "Rare")).orElseThrow();
        assertEquals("Guardian", guardian.label());
        assertNotEquals(guardian, CardKey.of(item(1, "[Lvl 1] Guardian", "Epic")).orElseThrow());
        assertTrue(CardKey.of(item(1, "+3", "Superpairs POWERUP")).orElseThrow().card(1, 1).powerup());
    }
}
