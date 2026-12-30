package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BulkSellTest {
    /** Word for word from recordings/live/2026-12-14-menus.jsonl.gz. */
    private static final List<String> INVENTORY = List.of("Instantly sell any items in your",
            "inventory that can be sold on the", "Bazaar.", "", " 1x Severed Hand for 7,611,697 coins",
            " 3x Paragon Shard for 3,510,232 coins", " 2x Festering Maggot for 1,682,178 coins",
            " 168x Foul Flesh for 1,670,542 coins", " 20x Revenant Shard for 533,276 coins",
            " 4x Golden Powder for 40,652 coins", " 2x Smite VI for 0.4 coins", "",
            "You earn: 14,898,092 coins", "", "Click to sell!");
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.parse("2026-12-14T12:00:00Z")),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.prices().name("SEVERED_HAND", "Severed Hand").bazaar("SEVERED_HAND", 7_700_000, 7_611_697)
                .bazaar("SHARD_PARAGON", 1_200_000, 1_170_077)
                .name("FESTERING_MAGGOT", "Festering Maggot").bazaar("FESTERING_MAGGOT", 850_000, 841_089)
                .name("FOUL_FLESH", "Foul Flesh").bazaar("FOUL_FLESH", 10_000, 9_943)
                .bazaar("SHARD_REVENANT", 27_000, 26_663)
                .name("GOLDEN_POWDER", "Golden Powder").bazaar("GOLDEN_POWDER", 10_200, 10_163)
                .bazaar("ENCHANTMENT_SMITE_6", 30_000, 0.2);
    }

    private static BulkSale.Reading read(String name, List<String> lore) {
        return BulkSale.read(name, lore).orElseThrow();
    }

    private List<String> hover(String name, List<String> lore) {
        var item = new MenuItem(47, "minecraft:chest", Optional.empty(), 1, name, lore);
        var menu = new Menu("bazaar_category", "Bazaar ➜ Farming", Optional.of("Farming"), 54, List.of(item));
        return game.services().tooltips().menuLines(menu, item).stream().map(line -> line.line().text()).toList();
    }

    private Optional<String> click(String name, List<String> lore) {
        var icon = ItemReader.read(Map.of("id", ItemGuard.MENU_ICON_ID), name, lore, 1).orElseThrow();
        return game.services().itemGuard().check(icon, Action.MENU);
    }

    @Test
    void readsTheButtonAndThePlayersOwnTax() {
        var reading = read("Sell Inventory Now", INVENTORY);
        assertEquals(7, reading.lines().size());
        assertEquals(0.99, reading.kept(0.5), 1e-6);
        var check = BulkSale.check(reading, Map.of(), game.prices(), 0.5);
        assertTrue(check.whole());
        assertEquals(List.of("Smite VI"), check.bad().stream().map(BulkSale.Row::name).toList());
        assertTrue(BulkSale.read("Sell Sacks Now", List.of("sacks on the Bazaar.", "", "Loading...")).isEmpty());
        assertTrue(BulkSale.read("Sell Inventory Now", List.of("You don't have anything to sell!")).isEmpty());
        assertTrue(BulkSale.read("Sell Sacks", INVENTORY).isEmpty());
    }

    @Test
    void anOrdinarySpreadIsQuietAndABadPriceAsksOnce() {
        assertEquals(List.of("Bad price: Smite VI, 0.4 of 59.4k"), hover("Sell Inventory Now", INVENTORY));
        assertTrue(click("Sell Inventory Now", INVENTORY).isEmpty());
        // Offers of 900k each for the two books, and an NPC that pays 2.5 times the Bazaar.
        game.prices().bazaar("ENCHANTMENT_SMITE_6", 900_000, 0.2).npc("FOUL_FLESH", 25_000);
        assertEquals(Optional.of("Foul Flesh and 1 more sell for under half, 4.3M lost"), click("Sell Inventory Now", INVENTORY));
        assertTrue(click("Sell Inventory Now", INVENTORY).isEmpty(), "the second click sells");
        assertTrue(click("Sell Inventory Now", INVENTORY).isPresent());
        game.kernel().settings().set(BulkSell.ASK, false);
        assertTrue(click("Sell Inventory Now", INVENTORY).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void npcAndOfferGainsAreNamed() {
        game.prices().bazaar("SEVERED_HAND", 9_000_000, 7_611_697).npc("FOUL_FLESH", 11_000);
        var lines = hover("Sell Inventory Now", INVENTORY);
        assertTrue(lines.getFirst().startsWith("As sell offers: 16."), lines.toString());
        assertEquals("Foul Flesh: an NPC pays +194.2k", lines.get(1));
    }

    @Test
    void aPriceNobodyPaysIsNoOffer() {
        game.prices().bazaar("ENCHANTMENT_SMITE_6", 900_000_000, 0.2).bazaarBook("ENCHANTMENT_SMITE_6",
                new BazaarBook(List.of(), List.of(), 50, 3, Instant.EPOCH));
        assertTrue(hover("Sell Inventory Now", INVENTORY).isEmpty());
        assertTrue(click("Sell Inventory Now", INVENTORY).isEmpty());
    }

    @Test
    void listedAndLockedItemsAskAlsoAfterAWarp() {
        var lore = List.of(" 1x Recombobulator 3000 for 5,000,000 coins", "", "You earn: 4,950,000 coins");
        game.prices().name("RECOMBOBULATOR_3000", "Recombobulator 3000").bazaar("RECOMBOBULATOR_3000", 5_100_000, 5_000_000);
        assertTrue(click("Sell Inventory Now", lore).isEmpty(), "a fair sale asks nothing, however rare the item");
        game.kernel().settings().set(BulkSell.KEEP, "Recombobulator 3000");
        assertEquals(Optional.of("it sells your Recombobulator 3000"), click("Sell Inventory Now", lore));
        assertTrue(click("Sell Inventory Now", lore).isEmpty(), "the second click sells");
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "garden", null));
        assertEquals(Optional.of("it sells your Recombobulator 3000"), click("Sell Inventory Now", lore));
        var settings = game.kernel().settings();
        settings.set(BulkSell.KEEP, "");
        assertTrue(click("Sell Inventory Now", lore).isEmpty());
        assertTrue(click("Sell Inventory Now", lore).isEmpty());
        settings.set(ItemLocks.LOCKED, "RECOMBOBULATOR_3000");
        assertEquals(Optional.of("Recombobulator 3000 is locked"), click("Sell Inventory Now", lore));
        assertTrue(click("Sell Inventory Now", lore).isEmpty());
        settings.set(ItemLocks.LOCKED, "");
        settings.set(SlotLock.SLOTS, "9");
        game.kernel().events().post(new InventorySnapshot(Map.of(9, ItemReader.read(Map.of("id", "RECOMBOBULATOR_3000"),
                "Recombobulator 3000", List.of(), 1).orElseThrow())));
        assertEquals(Optional.of("Recombobulator 3000 is in a locked slot"), click("Sell Inventory Now", lore));
        assertTrue(click("Sell Sacks Now", lore).isEmpty());
    }

    @Test
    void otherItemsCountOnlyWhenTheSumAgrees() {
        var lore = List.of(" 10x Umber Key for 1,000 coins", " 50x Other items for 5,000 coins", "", "You earn: 5,940 coins");
        var prices = new FixedPrices().name("UMBER_KEY", "Umber Key").bazaar("UMBER_KEY", 100, 100)
                .bazaar("COAL", 300, 100).bazaar("GEM", 300, 100);
        var reading = read("Sell Sacks Now", lore);
        var check = BulkSale.check(reading, Map.of("COAL", 50L, "UMBER_KEY", 10L), prices, 1);
        assertTrue(check.whole());
        assertEquals(9_900, check.offerGain(), 0.01);
        // An ignored product is in the sacks but not in the sale.
        check = BulkSale.check(reading, Map.of("COAL", 50L, "GEM", 500L), prices, 1);
        assertFalse(check.whole());
        assertEquals(0, check.offerGain(), 0.01);
    }

    @Test
    void gemstoneGlyphsAndUnknownNames() {
        var lore = List.of(" 196x \uE021 Fine Aquamarine Gemstone for 7,350,314 coins", " 2x Mystery for 5 coins",
                "You earn: 7,276,816 coins");
        var prices = new FixedPrices().name("FINE_AQUAMARINE_GEM", "Fine Aquamarine Gemstone")
                .bazaar("FINE_AQUAMARINE_GEM", 40_000, 37_501);
        var check = BulkSale.check(read("Sell Sacks Now", lore), Map.of(), prices, 1);
        assertEquals("Fine Aquamarine Gemstone", check.rows().getFirst().name());
        assertFalse(check.whole());
    }
}
