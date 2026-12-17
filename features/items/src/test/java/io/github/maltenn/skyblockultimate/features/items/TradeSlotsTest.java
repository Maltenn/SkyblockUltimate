package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlots.Side.*;

class TradeSlotsTest {
    static SkyblockItem item(String id, String name, int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), name, List.of(), count).orElseThrow();
    }

    static MenuItem slot(int index, String id, String name, String... lore) {
        return new MenuItem(index, "paper", Optional.ofNullable(id), 1, name, List.of(lore));
    }

    static Menu menu(MenuItem... items) {
        return new Menu("player_trade", "You       Player", Optional.empty(), 45, List.of(items));
    }

    @Test
    void grids() {
        for (int i = 0; i < 45; i++) {
            assertEquals(i >= 36 || i % 9 == 4 ? NONE : i % 9 < 4 ? YOU : THEM, TradeSlots.side(i));
        }
    }

    @Test
    void exactNamesBeforeFallbackAndNoReuse() {
        var menu = menu(slot(8, "A", "a"), slot(1, "A", "b"), slot(0, "A", "a"), slot(6, "C", "c"));
        var items = List.of(item("A", "a", 2), item("A", "a", 3), item("A", "b", 4),
                item("C", "renamed", 1), item("A", "extra", 1));
        var result = TradeSlots.assign(menu, items);
        assertEquals(Map.of(0, items.get(0), 8, items.get(1), 1, items.get(2), 6, items.get(3)), result.placed());
        assertEquals(List.of(items.getLast()), result.unplaced());
        assertTrue(TradeQuote.of(menu, items, new io.github.maltenn.skyblockultimate.testkit.FixedPrices(), null).partial());
        assertTrue(TradeSlots.assign(menu, List.of()).missing());
    }

    @Test
    void patterns() {
        assertEquals("Player", TradeSlots.partner("You       Player"));
        assertEquals("Player_2", TradeSlots.partner("You          [MVP+] Player_2"));
        assertEquals("", TradeSlots.partner("You alone"));
        for (var pattern : TradePatterns.ALL) {
            for (var text : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(text).matches());
                assertFalse(pattern.compiled().matcher("[VIP] Bob: " + text).matches());
            }
        }
    }
}
