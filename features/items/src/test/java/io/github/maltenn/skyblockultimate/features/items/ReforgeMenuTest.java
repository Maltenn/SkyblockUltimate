package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.*;

class ReforgeMenuTest {
    private Optional<ReforgeMenu.Reading> read(String title, int slot, List<String> button) {
        var sword = ReforgeAdviceTest.sword("gentle");
        var menu = new Menu("bazaar_item", title, Optional.empty(), 54, List.of(
                new MenuItem(slot, "sword", Optional.of("SWORD"), 1, sword.name(), sword.lore()),
                new MenuItem(slot == 13 ? 22 : 48, "button", Optional.empty(), 1, "Button", button),
                new MenuItem(32, "stone", Optional.empty(), 1, "Dragon Claw", List.of())));
        return ReforgeMenu.read(new MenuContents(Optional.of(menu),
                List.of(ReforgeAdviceTest.item("SWORD", "", "RARE SWORD"), sword)));
    }

    @Test void menus() {
        var smith = read(" Reforge Item ", 13, List.of("5,000 Coins", "Click to reforge!", " ")).orElseThrow();
        assertTrue(smith.buttonReady());
        assertEquals(5000, smith.buttonCoins().orElseThrow());
        assertEquals("gentle", smith.item().orElseThrow().reforge().orElseThrow());
        var hex = read("The Hex ➜ Reforges", 19, List.of("Click to reforge!", "No")).orElseThrow();
        assertFalse(hex.buttonReady());
        assertTrue(hex.buttonCoins().isEmpty());
        assertEquals(32, hex.stoneSlots().get("dragon claw"));
        assertTrue(hex.item().isPresent());
        assertTrue(read("The Hex ➜ Other", 19, List.of()).isEmpty());
        assertTrue(read("Anvil", 13, List.of()).isEmpty());
    }
}
