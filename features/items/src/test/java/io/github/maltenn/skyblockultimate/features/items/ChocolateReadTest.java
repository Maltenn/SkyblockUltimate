package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRead.*;

class ChocolateReadTest {
    static SkyblockItem icon(String name, String... lore) {
        return ItemReader.read(Map.of("id", "ICON"), name, List.of(lore), 1).orElseThrow();
    }

    private static Entry read(String... lore) {
        return entry(icon("Bar", lore), n -> Optional.of("PORK")).orElseThrow();
    }

    @Test
    void factoryReading() {
        for (boolean rate : List.of(true, false)) {
            var slot = new MenuItem(13, "paper", Optional.empty(), 1, "55,517,206,796 Chocolate",
                    rate ? List.of("Chocolate Production", "31,737.78 per second",
                            "All-time Chocolate: 379,343,228,937") : List.of());
            var menu = new Menu("chocolate_factory", "Chocolate Factory", Optional.empty(), 54, List.of(slot));
            assertEquals(new Factory(55517206796L, rate ? OptionalDouble.of(31737.78) : OptionalDouble.empty()),
                    factory(menu).orElseThrow());
        }
    }

    @Test
    void lastBlockOnly() {
        var bar = read("Cost", "20 Chocolate", "Click to trade!");
        assertTrue(bar.available());
        assertTrue(paysChocolate(bar.item()));
        assertEquals(20, bar.chocolate().orElseThrow());
        var extra = read("Cost", "3 Chocolate", "", "Cost:", "40 Chocolate", "8x Enchanted Pork", "1,940,000 Coins");
        assertFalse(extra.available());
        assertTrue(extra.readable());
        assertEquals(40, extra.chocolate().orElseThrow());
        assertEquals(1940000, extra.coins());
        assertEquals(List.of(new Material("Enchanted Pork", Optional.of("PORK"), 8)), extra.materials());
        assertFalse(paysChocolate(icon("Bar", "Cost", "12 Chocolate", "Cost", "3 Coins")));
        for (var line : List.of("Cost: 5,000 Bits", "Accept Offer", "Click to trade!"))
            assertTrue(entry(icon("Hoppity", line), Optional::of).isEmpty());
        assertTrue(entry(icon("Bits", "Cost", "5,000 Bits"), Optional::of).isEmpty());
        for (String odd : List.of("1 Chocolate", "???", "Cost: unknown", "99999999999999999999999 Chocolate"))
            assertFalse(read("Cost", "2 Chocolate", odd).readable());
    }

    @Test
    void optionsRequireBackLink() {
        var back = icon("Back", "To Chocolate Shop", "Chocolate Spent: 1,250,000,000");
        assertEquals(1250000000L, spent(List.of(back)).orElseThrow());
        assertEquals(Optional.of(Kind.OPTIONS), kind("Shop Trading Options", List.of(back)));
        assertTrue(kind("Shop Trading Options", List.of(icon("Back", "To Shop"))).isEmpty());
    }
}
