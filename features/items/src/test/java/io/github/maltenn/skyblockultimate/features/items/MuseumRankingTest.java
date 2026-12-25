package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.MuseumRanking.*;

class MuseumRankingTest {
    @Test void pricesAndPriority() {
        var prices = new FixedPrices().lowestBin("X", 120).npc("X", 7);
        var x = MuseumChainsTest.CHAINS.entries.get("X");
        var cheap = row(x, prices, null, Set.of());
        assertEquals(120, cheap.price());
        assertEquals(7, row(x, prices.valuation(Valuation.NPC), null, Set.of()).price());
        var high = new Row(new MuseumChains.Entry("H", 20, "", false, false, List.of("H")), "H", 200, false);
        assertTrue(order("xp_per_coin", false, 0).compare(high, cheap) < 0);
        assertTrue(order("cheapest", false, 0).compare(high, cheap) > 0);
        assertTrue(order("xp", false, 0).compare(high, cheap) < 0);
        assertTrue(order("xp", true, 0).compare(high, row(x, prices, null, Set.of("X"))) > 0);
        var bound = new MuseumChains.Entry("B", 100, "", false, true, List.of("X"));
        assertTrue(order("xp", false, 0).compare(high, row(bound, prices, null, Set.of())) < 0);
    }

    @Test void craftFallbackOnlyForMarket() {
        var crafts = new CraftCosts() {
            public Optional<CraftQuote> quote(String key) {
                return Optional.of(new CraftQuote(key, 45, CraftQuote.Route.CRAFT, Optional.empty(),
                        List.of(), false, Optional.empty(), Optional.empty()));
            }
            public Optional<CraftQuote> production(String key) { return Optional.empty(); }
            public Optional<CraftQuote> direct(String key) { return Optional.empty(); }
            public Map<String, Long> rawMaterials(String key, long count) { return Map.of(); }
            public long version() { return 0; }
        };
        var prices = new FixedPrices();
        var set = MuseumChainsTest.CHAINS.entries.get("TEST_SET");
        assertEquals(180, row(set, prices, crafts, Set.of()).price());
        assertFalse(Double.isFinite(row(set, prices.valuation(Valuation.NPC), crafts, Set.of()).price()));
    }

    @Test void ownedAndSellableCostsWhatItSellsFor() {
        var prices = new FixedPrices().lowestBin("X", 5_000_000).lowestBin("X_2", 90_000);
        var x = MuseumChainsTest.CHAINS.entries.get("X");
        var bought = row(MuseumChainsTest.CHAINS.entries.get("X_2"), prices, null, Set.of());
        var held = row(x, prices, null, Set.of("X"));
        assertEquals(5_000_000, held.resale());
        assertTrue(order("xp_per_coin", true, 1_000_000).compare(bought, held) < 0);
        assertTrue(order("xp_per_coin", true, 10_000_000).compare(bought, held) > 0);
        assertTrue(order("xp_per_coin", true, 0).compare(bought, held) > 0);
        var soulbound = row(x, prices, null, Set.of("X"), Set.of("X"));
        assertEquals(0, soulbound.resale());
        assertTrue(order("xp_per_coin", true, 1_000_000).compare(bought, soulbound) > 0);
        assertEquals(0, row(x, prices.valuation(Valuation.NPC), null, Set.of("X")).resale());
    }

    @Test void aSetWithAnUnpricedPieceHasNoPrice() {
        var set = MuseumChainsTest.CHAINS.entries.get("TEST_SET");
        var prices = new FixedPrices().lowestBin("A", 10).lowestBin("B", 10).lowestBin("C", 10);
        var row = row(set, prices, null, Set.of("A", "B", "C"));
        assertEquals("no price", row.cost());
        assertFalse(row.owned(), "one piece is still to find");
        assertEquals("40", row(set, prices.lowestBin("D", 10), null, Set.of()).cost());
        assertTrue(row(set, prices, null, Set.of("A", "B", "C", "D")).owned());
        // What nobody can price comes after everything with a price, whatever the order.
        var known = new Row(new MuseumChains.Entry("H", 1, "", false, false, List.of("H")), "H", 1e9, false);
        for (String sort : List.of("xp_per_coin", "cheapest")) assertTrue(order(sort, false, 0).compare(known, row) < 0, sort);
    }
}
