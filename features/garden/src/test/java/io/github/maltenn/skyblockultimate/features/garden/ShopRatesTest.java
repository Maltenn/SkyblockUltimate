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
        var rates = ShopRates.price(book, prices, false);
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
        var offer = ShopRates.price(book, prices, true);
        assertEquals(39, offer.rows().getFirst().rate().orElseThrow());
        assertEquals(34, offer.rows().get(1).rate().orElseThrow());
        prices.valuation(Valuation.NPC);
        var npc = ShopRates.price(book, prices, true);
        assertTrue(npc.best().isEmpty());
        assertEquals(16, npc.rows().getFirst().value().orElseThrow());
        assertTrue(npc.rows().getLast().value().isEmpty());
    }
}
