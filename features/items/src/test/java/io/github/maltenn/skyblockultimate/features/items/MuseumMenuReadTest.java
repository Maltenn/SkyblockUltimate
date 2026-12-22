package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.*;

class MuseumMenuReadTest {
    private static MenuItem slot(String material, String id, String name, String... lore) {
        return new MenuItem(10, "minecraft:" + material, Optional.ofNullable(id), 1, name, List.of(lore));
    }

    private static MuseumMenuRead read(String title, MenuItem... slots) {
        return MuseumMenuRead.read(new Menu(title.equals("Your Museum") ? "museum" : Menu.UNKNOWN,
                title, Optional.empty(), 54, List.of(slots)), MuseumChainsTest.CHAINS,
                new FixedPrices().name("X", "Sword").name("MEDAL", "Prize"));
    }

    @Test void pagesAndConfirmation() {
        var real = slot("stick", "X_3", "Sword III");
        var page = read("(2/5) Museum ➜ Armor Sets", slot("gray_dye", null, "Test Set"),
                slot("gray_dye", null, "Prize"), slot("arrow", null, "Go Back"),
                slot("glass_pane", "X", " "), real);
        assertEquals("Armor Sets", page.category);
        assertEquals(Map.of("TEST_SET", MISSING, "X_3", DONATED), page.states);
        assertEquals(MISSING, read("Museum ➜ Weapons", slot("gray_dye", null, "Sword")).states.get("X"));
        assertEquals(PENDING, read("Confirm Donation", real).states.get("X_3"));
    }

    @Test void taskAndRewards() {
        var task = read("Tasks ➜ Core", slot("book", null, "Museum Donations",
                "Total Progress: 54.5%", "                          2,016/3,698 XP"));
        assertEquals(2016L, task.xp);
        assertEquals(3698L, task.xpTotal);
        assertEquals(54.5, task.percent);
        var home = read("Your Museum", slot("book", null, "Museum Rewards", "Milestone: 11/30"),
                slot("stick", null, "Weapons", "Milestone: 20/40", "Items Donated: 100%"));
        assertEquals(11L, home.milestone);
        assertTrue(home.complete.get("Weapons"));
    }

    @Test void profileCountersRequireBothLines() {
        var icon = new MenuItem(34, "minecraft:book", Optional.empty(), 1, "Profile",
                List.of("Items Donated: 12/647", "Special Items Donated: 14"));
        var data = read("Profile", icon);
        assertEquals(12L, data.done);
        assertEquals(647L, data.total);
        assertEquals(14L, data.special);
        assertNull(read("Alex's Museum", slot("stick", "X", "Sword")));
    }
}
