package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class VisitorStockBookTest {
    private final VisitorStockBook book = new VisitorStockBook();
    private final FixedPrices prices = new FixedPrices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6);
    private SackStock stock = new SackStock(List.of());
    private long now;

    private VisitorStockBook.Result result(long count) {
        return book.calculate(Map.of("HAY", count), stock, prices, false, now, 1, "");
    }

    private void offer(String name, long amount) {
        book.read(new VisitorOffer(name, List.of(new VisitorOffer.Item("Enchanted Hay Bale", amount, true)),
                List.of(), 20));
    }

    @Test void queueWinsOverOpeningOrderAndAbsencePreservesIt() {
        offer("Sam", 3);
        offer("Duke", 4);
        assertTrue(result(5).visitors().get("Sam").ready());
        book.names(Optional.of("Duke, Sam, Lazy Miner"));
        book.names(Optional.empty());
        var r = result(5);
        assertEquals(1, r.covered());
        assertEquals(1, r.unread());
        assertFalse(r.complete());
        assertEquals(2, r.items());
        assertEquals(20, r.cost());
        var row = r.visitors().get("Sam").rows().getFirst();
        assertEquals(2, row.missing());
        assertEquals("Duke", row.shared());
        assertEquals("Sacks not read", row.flag());
        var skip = book.calculate(Map.of("HAY", 1L), stock, prices, true, 0, 1, "★ duKe ❤, Lazy Miner");
        assertEquals(List.of("Duke", "Lazy Miner"), skip.skipped());
        assertEquals(2, skip.items());
        assertEquals(12, skip.cost());
        book.names(Optional.of("Sam"));
        assertEquals(3, result(0).items());
        book.names(Optional.of(""));
        assertTrue(book.empty());
    }

    @Test void unknownPriceNameFallbackAndAmounts() {
        var menu = new Menu("unknown", "Sam", Optional.empty(), 54, List.of(
                new MenuItem(8, "minecraft:paper", Optional.empty(), 1, "Accept", List.of(
                        "Items Required:", "Fine Flour", "Enchanted Hay Bale x2,240", "Wheat x5", "Rewards:", "+20 Copper"))));
        book.read(VisitorOffer.read(menu, "").orElseThrow());
        stock = new SackStock(List.of(new SackStock.Entry("wheat", Optional.empty(), 3, true, 0)));
        var r = result(40);
        assertEquals(List.of("Enchanted Hay Bale", "Fine Flour", "Wheat"),
                r.shopping().stream().map(VisitorStockBook.Row::name).toList());
        assertEquals(2203, r.items());
        assertEquals(22000, r.cost());
        assertFalse(r.complete());
        assertEquals(1, r.shopping().get(1).missing());
        assertEquals(2, r.shopping().getLast().missing());
    }

    @Test void uncertainStockCannotAnnounceAndPartialNeedsReopen() {
        offer("Sam", 4);
        result(0);
        stock = new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 4, false, 0)));
        var estimate = result(0);
        assertEquals(1, estimate.covered());
        assertTrue(estimate.alerts().isEmpty());
        now = 7200000;
        stock = new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 4, true, 0)));
        var old = result(0);
        assertEquals("Sacks 2h old", old.visitors().get("Sam").rows().getFirst().flag());
        assertTrue(old.alerts().isEmpty());
        assertEquals(List.of("Sam"), result(4).alerts());
        book.partial();
        assertTrue(result(0).visitors().get("Sam").stale());
        offer("Sam", 6);
        var next = result(0);
        assertFalse(next.visitors().get("Sam").stale());
        assertEquals(2, next.items());
    }

    @Test void reliableTransitionsAndDebounce() {
        offer("Sam", 4);
        assertTrue(result(4).alerts().isEmpty());
        result(0);
        stock = new SackStock(List.of(new SackStock.Entry("Hay", Optional.of("HAY"), 3, true, 0)));
        var ready = result(1);
        assertEquals(List.of("Sam"), ready.alerts());
        assertTrue(ready.allCovered());
        result(0);
        now = 4999;
        assertTrue(result(1).alerts().isEmpty());
        result(0);
        now = 5001;
        assertTrue(result(1).allCovered());
    }

    @Test void invalidAndOverflowingOffersDoNotPartiallyReserve() {
        offer(" ", 2);
        offer("Sam", -1);
        offer("Sam", 0);
        assertTrue(book.empty());
        offer("Duke", 4);
        offer("Sam", Long.MAX_VALUE);
        assertEquals(4, result(0).items());
        assertFalse(result(0).visitors().containsKey("Sam"));
    }
}
