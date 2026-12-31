package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;
import static org.junit.jupiter.api.Assertions.*;

class ShopRatesTest {
    private final FixedPrices prices = new FixedPrices().bazaar("A", 100, 60).npc("A", 8).npc("B", 10);

    @Test void valueAndUnknowns() {
        var book = new ShopBook();
        var extra = new Material("Extra", Optional.of("B"), 2);
        var good = new ShopBook.Entry("A", "A", 2, Unit.BRASS, 5, 10, List.of(extra), true);
        book.put(Kind.SKYMART, "Tools", List.of(
                new ShopBook.Entry("A", "Z", 2, Unit.BRASS, 5, 30, List.of(), true), good,
                new ShopBook.Entry("A", "Loss", 0, Unit.BRASS, 1, 61, List.of(), true),
                new ShopBook.Entry("A", "Missing", 1, Unit.BRASS, 1, 0,
                        List.of(new Material("Ticket", Optional.empty(), 1)), true),
                new ShopBook.Entry("X", "Unknown", 1, Unit.BRASS, 1, 0, List.of(), true)), 0);
        var rates = ShopRates.price(book, prices, "auto", 0, .01);
        var first = rates.best().get(Unit.BRASS);
        assertEquals(good, first.entry());
        assertEquals(120, first.value().orElseThrow());
        assertEquals(18, first.rate().orElseThrow());
        assertEquals(-1, rates.rows().get(2).rate().orElseThrow());
        assertEquals("Ticket", rates.rows().get(3).missing());
        assertTrue(rates.rows().get(3).rate().isEmpty());
        assertTrue(rates.rows().get(4).value().isEmpty());
        var wallet = new ShopWallet();
        assertTrue(first.buys(wallet).isEmpty());
        assertTrue(rates.total(wallet, Unit.values()).isEmpty());
        wallet.set(Unit.BRASS, Optional.of(3L));
        assertEquals(0L, first.buys(wallet).orElseThrow());
        assertEquals(2L, first.shortage(wallet).orElseThrow());
        wallet.set(Unit.BRASS, Optional.of(13L));
        assertEquals(2L, first.buys(wallet).orElseThrow());
        assertEquals(234, rates.total(wallet, Unit.values()).orElseThrow());
        var offer = ShopRates.price(book, prices, "offer", 0, .01);
        assertEquals(39, offer.rows().getFirst().rate().orElseThrow());
        assertEquals(34, offer.rows().get(1).rate().orElseThrow());
        prices.valuation(Valuation.NPC);
        var npc = ShopRates.price(book, prices, "offer", 0, .01);
        assertTrue(npc.best().isEmpty());
        assertEquals(16, npc.rows().getFirst().value().orElseThrow());
        assertTrue(npc.rows().getLast().value().isEmpty());
    }

    private double rate(boolean offer, String key, int count) {
        var book = new ShopBook();
        book.put(Kind.SKYMART, "Tools", List.of(
                new ShopBook.Entry(key, key, count, Unit.BRASS, 1, 0, List.of(), true)), 0);
        return ShopRates.price(book, prices, offer ? "offer" : "auto", 125, .01).rows().getFirst().rate().orElseThrow();
    }

    /** The card said 235.5k per Silver medal for Anita's Ring where Resale beside it said 266.2k. */
    @Test void materialsCountAtWhatSellingThemPays() {
        var book = new ShopBook();
        book.put(Kind.SKYMART, "Tools", List.of(new ShopBook.Entry("A", "Same", 1, Unit.BRASS, 1, 0,
                List.of(new Material("A", Optional.of("A"), 1)), true)), 0);
        assertEquals(0, ShopRates.price(book, prices, "auto", 500, .01).rows().getFirst().rate().orElseThrow(), 1e-9);
    }

    @Test void whatSellingPays() {
        prices.lowestBin("AXE", 6_000_000);
        assertEquals(118.5, rate(false, "A", 2), 1e-6);
        assertEquals(98.75, rate(true, "A", 1), 1e-6);
        assertEquals(5_880_000, rate(false, "AXE", 1), 1e-6);
        assertEquals(11_640_000, rate(false, "AXE", 2), 1e-6);
        prices.averageBin("AXE", 900_000, 900_000);
        assertEquals(891_000, rate(false, "AXE", 1), 1e-6);
        prices.averageBin("AXE", 8_000_000, 8_000_000);
        assertEquals(5_880_000, rate(false, "AXE", 1), 1e-6);
        assertEquals(7_840_000, rate(true, "AXE", 1), 1e-6);
        assertEquals(10, rate(false, "B", 1));
        prices.valuation(Valuation.NPC);
        assertEquals(8, rate(true, "A", 1));
    }
}
