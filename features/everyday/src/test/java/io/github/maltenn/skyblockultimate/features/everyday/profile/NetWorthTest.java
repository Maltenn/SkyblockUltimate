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

class NetWorthTest {
    static SkyblockItem item(String id, String uuid, List<String> lore, Map<String, Object> attrs) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), id, lore, 1, Optional.empty(), "SWORD", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), attrs);
    }

    @Test void sortingAndMissingPrices() {
        var items = new ArrayList<Stack>();
        for (int i = 1; i <= 8; i++) items.add(new Stack("A", null, "a", i, false));
        items.add(new Stack("?", null, "unknown", 1, false));
        var sheet = NetWorth.compute(Map.of(INVENTORY, new Holding(4, items, null),
                PURSE, new Holding(1, List.of(), 20.0)), s -> s.key().equals("?") ?
                OptionalDouble.empty() : OptionalDouble.of(2), false, true, 5);
        assertEquals(92, sheet.total());
        var first = sheet.parts().getFirst();
        assertEquals(INVENTORY, first.category());
        assertEquals(1, first.unpriced());
        assertEquals(List.of(16L, 14L, 12L, 10L, 8L), first.top().stream().map(Rated::value).toList());
        assertEquals(1, sheet.oldest());
    }

    @Test void priorityAndEquippedColumnWithGaps() {
        var book = new NetWorthBook(new FixedPrices());
        var a = item("A", "a", List.of(), Map.of());
        var b = item("B", "b", List.of(), Map.of());
        var c = item("C", null, List.of(), Map.of());
        book.value("skyblock.armor_helmet", a, 1);
        book.inventory(new InventorySnapshot(Map.of(0, b)), 1);
        var slots = List.of(new MenuItem(0, "", Optional.of("A"), 1, "", List.of()),
                new MenuItem(3, "", Optional.of("B"), 1, "", List.of()),
                new MenuItem(14, "", Optional.of("C"), 1, "", List.of()));
        var menu = new Menu("wardrobe", "(2/2) Armor Sets", Optional.of("2/2"), 54, slots);
        var contents = new MenuContents(Optional.of(menu), List.of(a, b, c));
        assertTrue(book.menu(contents, 1));
        assertFalse(book.menu(contents, 2));
        book.value("wardrobe.slot", 15L, 2);
        var sheet = NetWorth.compute(book.holdings(), s -> OptionalDouble.of(10), false, true, 5);
        assertEquals(20, sheet.total());
        assertEquals(0, sheet.parts().getLast().value());
        assertEquals(WARDROBE, sheet.parts().getLast().category());
    }

    @Test void splitAndLumps() {
        var book = new NetWorthBook(new FixedPrices());
        var inv = new InventorySnapshot(Map.of(0, item("A", null, List.of("* Soulbound *"), Map.of()),
                1, item("B", null, List.of("* Co-op Soulbound *"), Map.of()),
                2, item("C", null, List.of(), Map.of("donated_museum", 1)),
                3, item("D", null, List.of("Soulbound"), Map.of())));
        book.inventory(inv, 1);
        book.value("items.storage_base_value", 50.0, 1);
        book.value("items.museum_value", 200.0, 1);
        Pricer prices = s -> OptionalDouble.of(10);
        var sheet = NetWorth.compute(book.holdings(), prices, false, false, 5);
        assertEquals(60, sheet.total());
        assertEquals(60, sheet.sellable());
        assertEquals(30, sheet.soulbound());
        assertTrue(sheet.parts().get(1).lumpOnly());
        assertTrue(sheet.parts().get(1).top().isEmpty());
        assertEquals(90, NetWorth.compute(book.holdings(), prices, false, true, 5).total());
        assertEquals(290, NetWorth.compute(book.holdings(), prices, true, true, 5).total());
    }

    @Test void armorOnlyFallsBackWhenIncomplete() {
        var book = new NetWorthBook(new FixedPrices());
        for (var piece : ProfileCapture.ARMOR)
            book.value("skyblock.armor_" + piece, item(piece, piece, List.of(), Map.of()), 10);
        book.value("wardrobe.value", 200L, 10);
        var all = NetWorth.compute(book.holdings(), s -> OptionalDouble.of(10), false, true, 5);
        assertEquals(40, all.total());
        var partial = NetWorth.compute(book.holdings(), s -> s.key().equals("BOOTS")
                ? OptionalDouble.empty() : OptionalDouble.of(10), false, true, 5);
        assertEquals(200, partial.total());
        assertEquals(1, partial.parts().getFirst().unpriced());
    }

    @Test void bank() {
        assertEquals(1200000000, NetWorth.bank("1.2B").orElseThrow());
        assertEquals(25000000, NetWorth.bank("25M").orElseThrow());
        assertEquals(120000, NetWorth.bank("120,000").orElseThrow());
        assertEquals(1200, NetWorth.bank("1.2k").orElseThrow());
        var book = new NetWorthBook(new FixedPrices());
        book.value("skyblock.bank", "?", 1);
        assertFalse(book.holdings().containsKey(BANK));
    }
}
