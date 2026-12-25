package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;

class CakeReadTest {
    static SkyblockItem cake(int year) {
        return ItemReader.read(Map.of("id", "NEW_YEAR_CAKE", "new_years_cake", year), "Odd", List.of(), 1)
                .orElseThrow();
    }

    static SkyblockItem bag(int health) {
        return ItemReader.read(Map.of("id", "NEW_YEAR_CAKE_BAG"), "Bag",
                List.of("Current Bonus: +" + health + "  Health"), 1).orElseThrow();
    }

    static MenuItem slot(int year, String id) {
        return new MenuItem(year, "minecraft:cake", Optional.ofNullable(id), 1,
                "New Year Cake (Year " + (year == 1000 ? "1,000" : year) + ")", List.of());
    }

    @Test void dataAndNames() {
        var other = ItemReader.read(Map.of("id", "STONE", "new_years_cake", 13), "", List.of(), 1).orElseThrow();
        var read = CakeRead.scan(List.of(cake(0), cake(8), other, bag(51)));
        assertEquals("8", read.years().encode());
        assertEquals(51, read.bonus());
        assertEquals(51, CakeRead.health(List.of("Current Bonus: +51\uE010 Health")));
        assertEquals(1000, CakeRead.year(slot(1000, "NEW_YEAR_CAKE")));
        assertEquals(4, CakeRead.year(slot(4, null)));
        assertEquals(-1, CakeRead.year(slot(4, "OTHER")));
    }

    @Test void places() {
        assertEquals("bag", CakeRead.place("New Year Cake Bag", "hub"));
        assertEquals("ender:1", CakeRead.place("Ender Chest", "hub"));
        assertEquals("ender:2", CakeRead.place("Ender Chest (2/5)", "hub"));
        assertEquals("backpack:3", CakeRead.place("Jumbo Backpack (Slot #3)", "hub"));
        assertEquals("backpack:9", CakeRead.place("Small Backpack ✦ (Slot #9)", "hub"));
        assertEquals("chest", CakeRead.place("Chest", "dynamic"));
        assertEquals("chest", CakeRead.place("Large Chest", "private_island"));
        assertNull(CakeRead.place("Chest", "hub"));
    }
}
