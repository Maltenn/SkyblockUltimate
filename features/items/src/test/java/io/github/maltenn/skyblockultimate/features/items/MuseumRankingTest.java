package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.MuseumRanking.*;

class MuseumRankingTest {
    @Test void missingPieceCanHaveUpgrades() {
        var f = new ShoppingListPlanTest();
        var prices = f.prices.cleanBin("BALE", 2000, 1).lowestBin("BALE", 100);
        var entry = new MuseumChains.Entry("BALE", 10, "", false, false, List.of("BALE"));
        var result = row(entry, prices, new CraftGraph(f.recipes, prices), Set.of());
        // Buying at 100 beats 1458 to craft, so 10 XP cost 10 coins each.
        assertEquals(10, result.rate());
        assertEquals(new Way(100, "", false), result.lacking().get("BALE"));
    }

    @Test void pricesAndPriority() {
        var prices = new FixedPrices().lowestBin("X", 120).npc("X", 7);
        var x = MuseumChainsTest.CHAINS.entries.get("X");
        var cheap = row(x, prices, null, Set.of());
        assertEquals(120, cheap.price());
        var ironman = row(x, prices.valuation(Valuation.NPC), null, Set.of());
        assertEquals("", ironman.cost(), "what an NPC pays for it is no price to get it");
        assertFalse(Double.isFinite(ironman.rate()));
        prices.valuation(Valuation.MARKET);
        var high = new Row(new MuseumChains.Entry("H", 20, "", false, false, List.of("H")), "H", 200, false);
        assertTrue(order("xp_per_coin", false, 0).compare(high, cheap) < 0);
        assertTrue(order("cheapest", false, 0).compare(high, cheap) > 0);
        assertTrue(order("xp", false, 0).compare(high, cheap) < 0);
        assertTrue(order("xp", true, 0).compare(high, row(x, prices, null, Set.of("X"))) > 0);
        var bound = new MuseumChains.Entry("B", 100, "", false, true, List.of("X"));
        assertTrue(order("xp", false, 0).compare(high, row(bound, prices, null, Set.of())) < 0);
    }

    private static CraftCosts quoting(double coins, CraftQuote.Route route) {
        return new CraftCosts() {
            public Optional<CraftQuote> quote(String key) {
                return coins <= 0 ? Optional.empty() : Optional.of(new CraftQuote(key, coins, route, Optional.of("r"),
                        List.of(), false, Optional.empty(), Optional.empty()));
            }
            public Optional<CraftQuote> production(String key) { return Optional.empty(); }
            public Optional<CraftQuote> direct(String key) { return Optional.empty(); }
            public Map<String, Long> rawMaterials(String key, long count) { return Map.of(); }
            public long version() { return 0; }
        };
    }

    @Test void theCheapestWayCounts() {
        var crafts = quoting(45, CraftQuote.Route.CRAFT);
        var prices = new FixedPrices();
        var set = MuseumChainsTest.CHAINS.entries.get("TEST_SET");
        assertEquals(180, row(set, prices, crafts, Set.of()).price());
        assertEquals(90, row(set, prices, crafts, Set.of("A", "B")).price(), "only what is still to get");
        var x = MuseumChainsTest.CHAINS.entries.get("X");
        assertEquals(45, row(x, prices.lowestBin("X", 120), crafts, Set.of()).price());
        assertEquals(120, row(x, prices, quoting(0, CraftQuote.Route.CRAFT), Set.of()).price());
        // The route planner knows no market there, so a quote is a shop or made from shop goods.
        prices.valuation(Valuation.NPC).npc("X", 7);
        var way = row(x, prices, quoting(100, CraftQuote.Route.NPC_SHOP), Set.of()).lacking().get("X");
        assertEquals(new Way(100, "NPC shop", false), way);
        assertFalse(Double.isFinite(row(x, prices, quoting(0, CraftQuote.Route.CRAFT), Set.of()).price()));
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
        var soulbound = new MuseumRanking(prices, null, null, new CraftAccess(PlayerProgress.NONE))
                .row(x, Set.of("X"), Set.of("X"));
        assertEquals(0, soulbound.resale());
        assertTrue(order("xp_per_coin", true, 1_000_000).compare(bought, soulbound) > 0);
        assertEquals(0, row(x, prices.valuation(Valuation.NPC), null, Set.of("X")).resale());
    }

    @Test void aSetWithAnUnpricedPieceHasNoPrice() {
        var set = MuseumChainsTest.CHAINS.entries.get("TEST_SET");
        var prices = new FixedPrices().lowestBin("A", 10).lowestBin("B", 10).lowestBin("C", 10);
        var row = row(set, prices, null, Set.of("A", "B", "C"));
        assertEquals("", row.cost());
        assertFalse(row.owned(), "one piece is still to find");
        assertEquals("40", row(set, prices.lowestBin("D", 10), null, Set.of()).cost());
        assertTrue(row(set, prices, null, Set.of("A", "B", "C", "D")).owned());
        // What nobody can price comes after everything with a price, whatever the order.
        var known = new Row(new MuseumChains.Entry("H", 1, "", false, false, List.of("H")), "H", 1e9, false);
        for (String sort : List.of("xp_per_coin", "cheapest")) assertTrue(order(sort, false, 0).compare(known, row) < 0, sort);
    }

    /** Every shop of the bundled recipes: a button exactly where /sbu area finds the seller. */
    @Test void theWayIsOfferedOnlyToSellersWithAPlace() throws java.io.IOException {
        var places = java.nio.file.Files.readAllLines(java.nio.file.Path.of(
                "../world/src/main/resources/data/world/area_places.csv")).stream()
                .filter(line -> !line.startsWith("#")).map(line -> line.split(",")[2].toLowerCase(Locale.ROOT)).toList();
        var shops = java.util.regex.Pattern.compile("\"([^\"]+) \\((?:Rift )?NPC\\)\"").matcher(java.nio.file.Files.readString(
                java.nio.file.Path.of("../../core/src/main/resources/skyblockultimate/recipes.json")));
        var sellers = new TreeSet<String>();
        while (shops.find()) sellers.add(shops.group(1));
        assertTrue(sellers.size() > 100, sellers.toString());
        var wrong = sellers.stream().filter(seller -> MuseumPanel.leads(seller)
                != places.stream().anyMatch(place -> place.contains(seller.toLowerCase(Locale.ROOT)))).toList();
        assertEquals(List.of(), wrong);
    }
}
