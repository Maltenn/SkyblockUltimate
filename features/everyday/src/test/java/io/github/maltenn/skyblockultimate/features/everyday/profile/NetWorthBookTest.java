package io.github.maltenn.skyblockultimate.features.everyday.profile;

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
        var slot = new MenuItem(10, "", Optional.of(item.id()), 1, item.name(), List.of());
        return new MenuContents(Optional.of(new Menu(type, type, Optional.of(detail), 54, List.of(slot))), List.of(item));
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

    @Test void petPriceKeyAndOldestSackRead() {
        var book = new NetWorthBook(new FixedPrices());
        var pet = new PetInfo("ENDER_DRAGON", Rarity.LEGENDARY, OptionalInt.of(100), 0, Optional.empty(), Optional.empty());
        var item = new SkyblockItem("PET", Optional.empty(), "Dragon", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(pet), Map.of());
        book.menu(page("pets", "1/1", item), 10);
        assertFalse(book.value("pet.name", "Dragon", 11));
        assertEquals("ENDER_DRAGON;4", book.holdings().get(PETS).items().getFirst().key());
        book.value("items.sack_stock", new SackStock(List.of(
                new SackStock.Entry("A", Optional.of("A"), 10, true, 3),
                new SackStock.Entry("B", Optional.of("B"), 20, true, 2))), 20);
        assertEquals(2, book.holdings().get(SACKS).seen());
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
}
