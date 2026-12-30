package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Category.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Stack;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class NetWorthBookTest {
    private static MenuContents page(String type, String detail, SkyblockItem item) {
        var icon = new MenuItem(4, "minecraft:bone", Optional.empty(), 1, type.equals("pets") ? "Pets" : "", List.of());
        var slot = new MenuItem(10, "", Optional.of(item.id()), 1, item.name(), List.of());
        return new MenuContents(Optional.of(new Menu(type, type, Optional.of(detail), 54, List.of(icon, slot))), List.of(item));
    }

    @Test void pagesSurviveRevisitAndShrink() {
        var book = new NetWorthBook(new FixedPrices());
        var a = NetWorthTest.item("A", "1", List.of(), Map.of());
        var b = NetWorthTest.item("B", "2", List.of(), Map.of());
        assertTrue(book.menu(page("accessory_bag", "1/2", a), 5));
        assertTrue(book.menu(page("accessory_bag", "2/2", b), 10));
        assertFalse(book.menu(page("accessory_bag", "1/2", a), 15));
        assertEquals(2, book.holdings().get(ACCESSORIES).items().size());
        assertTrue(book.menu(page("accessory_bag", "1/1", a), 20));
        assertEquals(1, book.holdings().get(ACCESSORIES).items().size());
        assertFalse(book.menu(new MenuContents(page("accessory_bag", "1/1", b).menu(), List.of(a)), 25));
        assertEquals("A", book.holdings().get(ACCESSORIES).items().getFirst().key());
    }

    @Test void theArrowInTheHotbarBelongsToTheQuiver() {
        var book = new NetWorthBook(new FixedPrices());
        var a = NetWorthTest.item("A", "1", List.of(), Map.of());
        var arrow = NetWorthTest.item("ARROW", null, List.of(), Map.of("quiver_arrow", 1));
        book.inventory(new InventorySnapshot(Map.of(0, a, 8, arrow)), 5);
        assertEquals(List.of("A"), book.holdings().get(INVENTORY).items().stream().map(Stack::key).toList());
    }

    /** As saved before the bags, the essence and the vault were counted. */
    @Test void anOldSaveStillLoads() {
        var book = NetWorthBook.load(new FixedPrices(), """
                {"worn":2,"readings":[{"page":{"category":"PETS","index":1},"data":{"seen":5,"items":[{"key":"BEE;4","count":1,"soulbound":false}]}},
                {"page":{"category":"STORAGE","index":-1},"data":{"seen":7,"items":[],"lump":900.0}}]}""");
        assertEquals("BEE;4", book.holdings().get(PETS).items().getFirst().key());
        assertEquals(900.0, book.holdings().get(STORAGE).lump());
        assertFalse(book.holdings().containsKey(QUIVER));
    }

    @Test void petPriceKeyAndOldestSackRead() {
        var book = new NetWorthBook(new FixedPrices());
        var pet = new PetInfo("ENDER_DRAGON", Rarity.LEGENDARY, OptionalInt.of(100), 0, Optional.empty(), Optional.empty());
        var item = new SkyblockItem("PET", Optional.empty(), "Dragon", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(pet), Map.of());
        book.menu(page("pets", "1/1", item), 10);
        assertFalse(book.value("pet.name", "Dragon", 11));
        assertEquals("ENDER_DRAGON;4+100", book.holdings().get(PETS).items().getFirst().key());
        book.value("items.sack_stock", new SackStock(List.of(
                new SackStock.Entry("A", Optional.of("A"), 10, true, 3),
                new SackStock.Entry("B", Optional.of("B"), 20, true, 2))), 20);
        assertEquals(2, book.holdings().get(SACKS).seen());
    }

    /** The Forge opens a menu with the title "Pets" too. It lists a few pets and must not replace all of ours. */
    @Test void theForgePetChoiceIsNotThePetsMenu() {
        var book = new NetWorthBook(new FixedPrices());
        var info = new PetInfo("BEE", Rarity.LEGENDARY, OptionalInt.of(100), 0, Optional.empty(), Optional.empty());
        var pet = new SkyblockItem("PET", Optional.empty(), "Bee", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(info), Map.of());
        assertTrue(book.menu(page("pets", "1/2", pet), 10));
        assertTrue(book.menu(page("pets", "2/2", pet), 20));
        var slot = new MenuItem(10, "", Optional.of("PET"), 1, "Bee", List.of());
        var forge = new Menu("pets", "Pets", Optional.empty(), 54, List.of(slot));
        assertFalse(book.menu(new MenuContents(Optional.of(forge), List.of(pet)), 30));
        assertEquals(2, book.holdings().get(PETS).items().size());
    }

    /** Looking again at the same page makes the reading new, but a remembered estimate stays as old as it is. */
    @Test void onlyWhatTheGameShowsCountsAsSeenAgain() {
        var book = new NetWorthBook(new FixedPrices());
        var a = NetWorthTest.item("A", "1", List.of(), Map.of());
        long day = 86_400_000L;
        book.menu(page("accessory_bag", "1/1", a), 0);
        book.value("skyblock.purse", 5L, 0);
        book.value("items.storage_base_value", 7.0, 0);
        book.value("items.equipment_belt", "Belt", 0);
        assertTrue(book.menu(page("accessory_bag", "1/1", a), day));
        assertTrue(book.value("skyblock.purse", 5L, day));
        assertFalse(book.value("items.storage_base_value", 7.0, day));
        assertFalse(book.value("items.equipment_belt", "Belt", day));
        assertEquals(day, book.holdings().get(ACCESSORIES).seen());
        assertEquals(day, book.holdings().get(PURSE).seen());
        assertEquals(0, book.holdings().get(STORAGE).seen());
        assertEquals(0, book.holdings().get(EQUIPMENT).seen());
    }

    private static StorageStock.Page storage(String storage, int number, long seen, StorageStock.Entry... entries) {
        return new StorageStock.Page(storage, number, seen, List.of(entries));
    }

    @Test void storagePagesReplaceTheirSum() {
        var prices = new FixedPrices();
        var book = new NetWorthBook(prices);
        Pricer ten = s -> OptionalDouble.of(10);
        assertTrue(book.value("items.storage_base_value", 7.0, 5));
        var sword = new StorageStock.Entry("SWORD", Optional.of(StorageStock.fingerprint("one")), "Sword", 1, true);
        var gems = new StorageStock.Entry("GEM", Optional.empty(), "Gem", 5, false);
        var both = new StorageStock(List.of(storage("ender_chest", 1, 10, sword), storage("backpack", 1, 20, gems)));
        assertTrue(book.value("items.storage_stock", both, 30));
        assertFalse(book.value("items.storage_stock", both, 40));
        assertFalse(book.value("items.storage_base_value", 999.0, 40));
        var sheet = NetWorth.compute(book.holdings(), ten, false, true, 5);
        assertEquals(60, sheet.total());
        assertEquals(10, sheet.soulbound());
        assertEquals(10, sheet.oldest());
        assertFalse(sheet.parts().getFirst().lumpOnly());

        // The sword was taken out: until the page is opened again it is in both places, and counts once.
        book.inventory(new InventorySnapshot(Map.of(0, NetWorthTest.item("SWORD", "one", List.of(), Map.of()))), 50);
        sheet = NetWorth.compute(book.holdings(), ten, false, true, 5);
        assertEquals(60, sheet.total());

        String json = book.save(sheet);
        assertFalse(json.contains("GEM"), "the storage preview keeps the items itself");
        var loaded = NetWorthBook.load(prices, json);
        assertEquals(60, NetWorth.compute(loaded.holdings(), ten, false, true, 5).total());
        loaded.merge(book);
        assertEquals(book.holdings().get(STORAGE), loaded.holdings().get(STORAGE), "no sum beside the pages");

        assertFalse(book.value("items.storage_stock", null, 60), "switched off, still known");
        assertTrue(book.value("items.storage_stock", new StorageStock(List.of(storage("backpack", 1, 20))), 70));
        assertNull(book.holdings().get(STORAGE), "emptied");
    }

    @Test void theVaultAndTheBagsCountOnTheirOwn() {
        var book = new NetWorthBook(new FixedPrices());
        Pricer ten = s -> OptionalDouble.of(10);
        var one = new StorageStock.Entry("GEM", Optional.empty(), "Gem", 1, false);
        assertTrue(book.value("items.storage_stock", new StorageStock(List.of(storage("ender_chest", 1, 10, one),
                storage("personal_vault", 1, 10, one), storage("rift_storage", 1, 10, one))), 20));
        assertEquals(20, NetWorth.compute(book.holdings(), ten, false, true, 5).total(), "the vault is not page one");
        var bait = NetWorthTest.item("BAIT", null, List.of(), Map.of());
        assertTrue(book.menu(page("quiver", "1/1", bait), 30));
        for (String title : List.of("Fishing Bag", "(1/2) Potion Bag", "(2/2) Potion Bag")) {
            var menu = new Menu("", title, Optional.empty(), 54, page("x", "1/1", bait).menu().orElseThrow().items());
            assertTrue(book.menu(new MenuContents(Optional.of(menu), List.of(bait)), 30), title);
        }
        assertFalse(book.menu(page("", "1/1", bait), 30));
        assertEquals(2, book.holdings().get(POTION_BAG).items().size());
        var baits = new Menu("", "Bait Bag", Optional.empty(), 54, page("x", "1/1", bait).menu().orElseThrow().items());
        assertTrue(book.menu(new MenuContents(Optional.of(baits), List.of(bait)), 30));
        assertEquals(2, book.holdings().get(FISHING_BAG).items().size(), "the Bait Bag does not replace the Fishing Bag");
        var rods = new Menu("", "Fishing Bag", Optional.empty(), 54, page("x", "1/1", bait).menu().orElseThrow().items());
        book.menu(new MenuContents(Optional.of(rods), List.of(bait)), 400_000);
        assertEquals(2, book.holdings().get(FISHING_BAG).items().size(), "and the other way round");
        assertTrue(book.value("items.essence_owned", Map.of("Wither", 5L, "Ice", 0L), 40));
        assertFalse(book.value("items.essence_owned", Map.of("Wither", 5L), 400_000));
        assertEquals("ESSENCE_WITHER", book.holdings().get(ESSENCE).items().getFirst().key());
        assertTrue(book.value("foraging.box_value", 700L, 40));
        assertEquals(20 + 40 + 10 + 50 + 700, NetWorth.compute(book.holdings(), ten, false, true, 5).total());
    }

    @Test void theBaitBagOfAnOlderFileIsNotCountedTwice() {
        var prices = new FixedPrices();
        var bait = NetWorthTest.item("BAIT", null, List.of(), Map.of());
        var items = page("x", "1/1", bait).menu().orElseThrow().items();
        var old = new NetWorthBook(prices);
        // Before, the Bait Bag was saved as page one of the Fishing Bag.
        old.menu(new MenuContents(Optional.of(new Menu("", "Fishing Bag", Optional.empty(), 54, items)), List.of(bait)), 30);
        String json = old.save(NetWorth.compute(old.holdings(), s -> OptionalDouble.of(2), false, true, 5));
        assertEquals(1, NetWorthBook.load(prices, json).holdings().get(FISHING_BAG).items().size());
        var book = NetWorthBook.load(prices, json.replace(",\"baitPages\":true", ""));
        book.menu(new MenuContents(Optional.of(new Menu("", "Bait Bag", Optional.empty(), 54, items)), List.of(bait)), 40);
        assertEquals(1, book.holdings().get(FISHING_BAG).items().size());
    }

    @Test void codecAndBadData() {
        var prices = new FixedPrices();
        var book = new NetWorthBook(prices);
        book.inventory(new InventorySnapshot(Map.of(0, NetWorthTest.item("A", "private-uuid",
                List.of("* Soulbound *"), Map.of()))), 12);
        book.value("skyblock.bank", "1.2B", 4);
        var sheet = NetWorth.compute(book.holdings(), s -> OptionalDouble.of(2), false, true, 5);
        String json = book.save(sheet);
        assertFalse(json.contains("private-uuid"));
        assertEquals(book.holdings(), NetWorthBook.load(prices, json).holdings());
        for (String bad : List.of("{", "null", "{}", "[1]", "{\"readings\":[null]}"))
            assertTrue(NetWorthBook.load(prices, bad).holdings().isEmpty());
    }

    /** One stack changes at a time. The others are not read again, but still count. */
    @Test void oneChangedStackKeepsTheOthers() {
        var book = new NetWorthBook(new FixedPrices());
        var a = NetWorthTest.item("A", "1", List.of("* Soulbound *"), Map.of());
        var b = NetWorthTest.item("B", null, List.of(), Map.of());
        assertTrue(book.inventory(new InventorySnapshot(Map.of(3, a, 20, b)), 1));
        assertFalse(book.inventory(new InventorySnapshot(Map.of(3, a, 20, b)), 2));
        assertTrue(book.inventory(new InventorySnapshot(Map.of(3, a, 20, NetWorthTest.item("C", null, List.of(), Map.of()))), 3));
        assertEquals(List.of("A", "C"), book.holdings().get(INVENTORY).items().stream().map(Stack::key).toList());
        assertTrue(book.holdings().get(INVENTORY).items().getFirst().soulbound());
        assertTrue(book.inventory(new InventorySnapshot(Map.of(20, a)), 4));
        assertTrue(book.inventory(new InventorySnapshot(Map.of(3, b, 20, a)), 5));
        assertEquals(List.of("B", "A"), book.holdings().get(INVENTORY).items().stream().map(Stack::key).toList());
    }

    /** A corrected wording counts for items that were already read, also without the literal of the built-in one. */
    @Test void correctedSoulboundWordingReadsTheSameItemsAgain() {
        var book = new NetWorthBook(new FixedPrices());
        var carried = new InventorySnapshot(Map.of(0, NetWorthTest.item("A", null, List.of("* Bound to you *"), Map.of())));
        book.inventory(carried, 1);
        assertFalse(book.holdings().get(INVENTORY).items().getFirst().soulbound());
        try {
            TextPattern.applyRemote(Map.of(NetWorthPatterns.SOULBOUND.key(), new PatternOverride("[*] Bound to you [*]",
                    List.of("* Bound to you *"))), ignored -> false);
            assertTrue(book.inventory(carried, 2));
            assertTrue(book.holdings().get(INVENTORY).items().getFirst().soulbound());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
    }

    private static SkyblockItem pet(String type, int level) {
        var info = new PetInfo(type, Rarity.LEGENDARY, OptionalInt.of(level), 0, Optional.empty(), Optional.empty());
        return new SkyblockItem("PET", Optional.empty(), type, List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(info), Map.of());
    }

    private static MenuContents pets(String detail, String order, SkyblockItem item) {
        var plain = page("pets", detail, item).menu().orElseThrow();
        var items = new ArrayList<>(plain.items());
        items.add(new MenuItem(52, "minecraft:hopper", Optional.empty(), 1, "Sort", List.of("", "▶ " + order)));
        return new MenuContents(Optional.of(new Menu("pets", "pets", Optional.of(detail), 54, items)), List.of(item));
    }

    private static List<String> keys(NetWorthBook book) {
        return book.holdings().get(PETS).items().stream().map(Stack::key).sorted().toList();
    }

    /** In the live recording of 2026-12-14 a click on Sort took 1.5B of pets out of the net worth. */
    @Test void sortingThePetsMenuLosesNoPet() {
        var prices = new FixedPrices();
        var book = new NetWorthBook(prices);
        var dragon = pet("GOLDEN_DRAGON", 137);
        var bee = pet("BEE", 8);
        book.menu(pets("1/2", "Rarity", dragon), 10);
        book.menu(pets("2/2", "Rarity", bee), 20);
        var both = List.of("BEE;4", "GOLDEN_DRAGON;4+100");
        assertEquals(both, keys(book));
        book.menu(pets("1/2", "A to Z", bee), 30);
        assertEquals(both, keys(book), "page 1 in the new order says nothing about the dragon");
        // Before the buttons have loaded the order is not known.
        assertFalse(book.menu(page("pets", "1/2", dragon), 35));
        book = NetWorthBook.load(prices, book.save(new Sheet(0, 0, 0, 0, List.of())));
        assertEquals(both, keys(book));
        book.menu(pets("2/2", "A to Z", dragon), 40);
        assertEquals(both, keys(book));
        book.menu(pets("2/2", "A to Z", bee), 50);
        assertEquals(List.of("BEE;4", "BEE;4"), keys(book), "read again in the same order: the dragon is gone");
    }

    @Test void aTrainedPetCountsAtThePriceOfATrainedOne() {
        var prices = new FixedPrices().lowestBin("GUARDIAN;4", 100_000).lowestBin("GUARDIAN;4+100", 5_000_000);
        var live = new NetWorthPrices(prices);
        live.reset("auto", "");
        var book = new NetWorthBook(prices);
        book.pricing(live);
        book.menu(page("pets", "1/2", pet("GUARDIAN", 1)), 10);
        book.menu(page("pets", "2/2", pet("GUARDIAN", 100)), 20);
        assertEquals(List.of(100_000.0, 5_000_000.0), book.holdings().get(PETS).items().stream()
                .map(stack -> live.price(stack).orElseThrow()).toList());
        // Remembered from an earlier day, and nobody sells one with this skin any more.
        assertEquals(5_000_000, live.price(new Stack("GUARDIAN;4@GUARDIAN_X+100", null, null, 1, false)).orElseThrow());
    }
}
