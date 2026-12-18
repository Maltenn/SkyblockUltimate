package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class AnvilSlotsTest {
    private final List<String> lore = List.of("10 XP Levels", "Apply Cost: 140 Exp Levels");
    private final MenuItem book = new MenuItem(33, "book", Optional.of("ENCHANTED_BOOK"), 1, "Book", lore);

    private MenuContents contents(String type, MenuItem... slots) {
        var menu = new Menu(type, "Anvil", Optional.empty(), 54, List.of(slots));
        return new MenuContents(Optional.of(menu), List.of(
                ItemReader.read(Map.of("id", "ENCHANTED_BOOK"), "Book", List.of(), 1).orElseThrow(),
                ItemReader.read(Map.of("id", "ENCHANTED_BOOK"), "Book", lore, 1).orElseThrow()));
    }

    @Test
    void matchesBothFieldsAndRequiresId() {
        var contents = contents("anvil", book, new MenuItem(29, "pane", Optional.empty(), 1, "Book", lore),
                new MenuItem(13, "book", book.skyblockId(), 1, "Missing", lore));
        var reading = AnvilSlots.read(contents).orElseThrow();
        assertEquals(contents.items().getLast(), reading.right().orElseThrow());
        assertTrue(reading.left().isEmpty());
        assertTrue(reading.preview().isEmpty());
        assertTrue(reading.bookCost());
        assertEquals(140, reading.cost().orElseThrow());
        assertTrue(AnvilSlots.read(contents("other", book)).isEmpty());
    }

    @Test
    void buttonWins() {
        var button = new MenuItem(22, "button", Optional.empty(), 1, "Combine", List.of(" 350 XP Levels "));
        var reading = AnvilSlots.read(contents("anvil", book, button)).orElseThrow();
        assertEquals(350, reading.cost().orElseThrow());
        assertFalse(reading.bookCost());
    }
}
