package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneRead.*;

class FortuneReadTest {
    static final List<String> LORE = """
            Stats that influence how many drops
            you receive and how many pests
            spawn when farming.

             \uE019 Bonus Pest Chance 118%
             \uE02B Overbloom 38
             \uE051 Farming Fortune 506.6
             \uE051 Wheat Fortune 57.5
             \uE051 Carrot Fortune 54.76
             \uE051 Potato Fortune 79.71
             \uE051 Pumpkin Fortune 30
             \uE051 Sugar Cane Fortune 30.5
             \uE051 Melon Slice Fortune 55.55
             \uE051 Cactus Fortune 30.93
             \uE051 Cocoa Beans Fortune 31.94
             \uE051 Mushroom Fortune 39.63
             \uE051 Nether Wart Fortune 59.06
             \uE051 Sunflower Fortune 10.77
             \uE051 Moonflower Fortune 43.72
             \uE051 Wild Rose Fortune 47.19

            Click for details!
            """.lines().toList();

    static MenuItem item(String name, String... lore) {
        return new MenuItem(10, "paper", Optional.empty(), 1, name, List.of(lore));
    }

    static Menu menu(String title, MenuItem... items) {
        return new Menu("unknown", title, Optional.empty(), 54, List.of(items));
    }

    static final Menu SCREEN = new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54,
            List.of(new MenuItem(9, "paper", Optional.empty(), 1, "Farming Stats", LORE),
                    item("Cloak", "Farming Fortune: +9.9", "LEGENDARY CLOAK"),
                    new MenuItem(11, "helmet", Optional.empty(), 1, "Fermento",
                            List.of("Farming Fortune: +77 (+25) (+10)", "a MYTHIC HELMET a"))));

    @Test void allCropsAndGear() {
        var read = equipment(SCREEN, 42);
        assertEquals(118, read.chance());
        assertEquals(14, read.stats().size());
        assertEquals(506.6d, read.stats().get("Farming"));
        assertEquals(57.5d, read.stats().get("Wheat"));
        assertEquals(54.76d, read.stats().get("Carrot"));
        assertEquals(79.71d, read.stats().get("Potato"));
        assertEquals(30d, read.stats().get("Pumpkin"));
        assertEquals(30.5d, read.stats().get("Sugar Cane"));
        assertEquals(55.55d, read.stats().get("Melon Slice"));
        assertEquals(30.93d, read.stats().get("Cactus"));
        assertEquals(31.94d, read.stats().get("Cocoa Beans"));
        assertEquals(39.63d, read.stats().get("Mushroom"));
        assertEquals(59.06d, read.stats().get("Nether Wart"));
        assertEquals(10.77d, read.stats().get("Sunflower"));
        assertEquals(43.72d, read.stats().get("Moonflower"));
        assertEquals(47.19d, read.stats().get("Wild Rose"));
        assertEquals(77, read.armor().amount("Wheat"));
        assertEquals(9.9, read.equipment().amount("Carrot"));
        var tool = gear(List.of("Farming Fortune: +77 (+25) (+10)", "Wheat Fortune: +4", "Foraging Fortune: +59.5 (+4.5) (+5)"));
        assertEquals(81, tool.amount("Wheat"));
        assertEquals(77, tool.amount("Carrot"));
    }

    @Test void preciseDetailAndTab() {
        assertEquals(Map.entry("Wheat", 57.5), detail(item("\uE051 Wheat Fortune 57.5", "Total Fortune: +57.5\uE051")));
        assertEquals(Map.entry("Carrot", 54.76), detail(item("Carrot Fortune 54.8", "Total Fortune: +54.76")));
        assertNull(detail(item("Farming Fortune 506.6", "Total Fortune: +5")));
        assertEquals(Map.of("Farming", 297d, "Wheat", 123d),
                tab(List.of(" Farming Fortune: \uE051297", " Wheat Fortune: \uE051123"), 1).stats());
        assertEquals(1234.5, tab(List.of(" Farming Fortune: 1,234.5"), 1).stats().get("Farming"));
        assertEquals("melon_slice", id("Melon"));
    }

    @Test void upgradesAndAnita() {
        assertEquals(new FortuneSnapshot.Upgrade(5, 9, 25), upgrade(item("Wheat", "Current Tier: 5/9", "Wheat Fortune: +25\uE051")));
        assertEquals(new FortuneSnapshot.Upgrade(7, 9, 35), upgrade(item("Potato", "Current Tier: 7/9", "Potato Fortune: +35")));
        var offer = anita(List.of("Permanently gain +4\uE051 Farming", "Fortune per tier.",
                "You have: +12\uE051 Farming Fortune", "Cost", "Gold medal x2", "Jacob's Ticket x100"));
        assertEquals(3, offer.tier());
        assertEquals(12, offer.current());
        assertEquals(100, offer.tickets());
        assertEquals("2 Gold", offer.medals());
        assertEquals(6, anita(List.of("Permanently gain +6 Farming", "You have: +12 Farming Fortune")).gain());
        assertEquals(-1, reward(List.of("+57.6 Farming Fortune"), false));
    }

    @Test void recordedTable() {
        var table = infestation(FortunePatterns.INFESTATION.examples());
        assertEquals(1, table.included());
        int[] expected = {0, 5, 15, 30, 50, 50};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], table.percent(i + 4));
    }
}
