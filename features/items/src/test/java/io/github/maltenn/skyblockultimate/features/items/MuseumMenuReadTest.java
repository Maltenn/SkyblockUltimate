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

    @Test void setNamesFromTheMenu() {
        // SkyOcean museum_exceptions.json: "necron's armor" is POWER_WITHER, not NECRON.
        var chains = new MuseumChains(List.of(MuseumChainsTest.item("PW_HELMET", "POWER_WITHER", null),
                MuseumChainsTest.item("PW_BOOTS", "POWER_WITHER", null),
                MuseumChainsTest.item("ANGLER_HELMET", "ANGLER", null),
                MuseumChainsTest.item("S1", "SALMON", null), MuseumChainsTest.item("S2", "SALMON_NEW", null),
                MuseumChainsTest.item("PLATE", null, null)));
        var prices = new FixedPrices().name("PW_HELMET", "Necron's Helmet").name("PW_BOOTS", "Necron's Boots")
                .name("S1", "Salmon Helmet").name("S2", "Salmon Boots").name("PLATE", "Angler Set");
        assertEquals("POWER_WITHER", chains.set("Necron's Armor", prices));
        assertEquals("ANGLER", chains.set("Angler Armor", prices));
        assertNull(chains.set("Salmon Armor", prices), "two sets share the name");
        assertNull(chains.set("Angler Set", prices), "a single item has that name");
        var page = MuseumMenuRead.read(new Menu(Menu.UNKNOWN, "Museum ➜ Armor Sets", Optional.empty(), 54, List.of(
                slot("gray_dye", null, "✖ Necron's Armor"), slot("gray_dye", null, "✖ Angler Set"))), chains, prices);
        assertEquals(Map.of("POWER_WITHER", MISSING, "PLATE", MISSING), page.states);
    }

    @Test void anotherPlayersProfileIsNotOurs() {
        // testkit recordings/live/2026-12-14-menus, slot 34 of a player opened by right-click
        var icon = new MenuItem(34, "minecraft:player_head", Optional.empty(), 1, "[MVP+] Player35's Museum",
                List.of("Profile: Papaya", "", "Items Donated: 12/647", "Special Items Donated: 1", "", "Click to visit!"));
        assertNull(read("Player35's Profile", icon));
        assertNull(read("Alex's Museum", slot("stick", "X", "Sword")));
    }
}
