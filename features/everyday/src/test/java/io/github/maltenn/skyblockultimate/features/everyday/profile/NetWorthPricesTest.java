package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Category.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Stack;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NetWorthPricesTest {
    private final FixedPrices source = new FixedPrices().bazaar("A", 12, 10).lowestBin("A", 15)
            .npc("A", 5).lowestBin("B", 20).npc("C", 1).bazaar("D", 6, 4);
    private final NetWorthPrices prices = new NetWorthPrices(source);

    private OptionalDouble price(String key) {
        return prices.price(new Stack(key, null, key, 1, false));
    }

    @Test void marketChains() {
        prices.reset("auto", "");
        assertEquals(10, price("A").orElseThrow());
        prices.reset("instant_sell", "");
        assertEquals(10, price("A").orElseThrow());
        assertEquals(20, price("B").orElseThrow());
        assertEquals(1, price("C").orElseThrow());
        prices.reset("sell_order", "");
        assertEquals(12, price("A").orElseThrow());
        assertEquals(20, price("B").orElseThrow());
        assertTrue(price("C").isEmpty());
        prices.reset("lowest_bin", "");
        assertEquals(15, price("A").orElseThrow());
        assertEquals(4, price("D").orElseThrow());
        assertTrue(price("C").isEmpty());
    }

    @Test void npcAlwaysWins() {
        for (String mode : ProfileViewer.PRICE.choices()) {
            source.valuation(Valuation.NPC);
            prices.reset(mode, "");
            assertEquals(5, price("A").orElseThrow());
            assertTrue(price("B").isEmpty());
            source.valuation(Valuation.MARKET);
            for (String restricted : List.of("Ironman", "Stranded", "Bingo")) {
                prices.reset(mode, restricted);
                assertEquals(5, price("A").orElseThrow());
            }
        }
    }

    @Test void warmCacheAndRecomputeCost() {
        var fake = new Prices() {
            int calls;
            public OptionalDouble bazaarSell(String key) { calls++; return OptionalDouble.of(10); }
            public OptionalDouble bazaarBuy(String key) { throw new AssertionError(); }
            public OptionalDouble lowestBin(String key) { throw new AssertionError(); }
            public OptionalDouble npcSell(String key) { throw new AssertionError(); }
            public String priceKey(SkyblockItem item) { return item.id(); }
            public OptionalDouble value(SkyblockItem item) { throw new AssertionError(); }
            public Optional<Instant> bazaarUpdated() { return Optional.empty(); }
            public Optional<Instant> lowestBinUpdated() { return Optional.empty(); }
        };
        var cache = new NetWorthPrices(fake);
        cache.reset("auto", "");
        var items = new ArrayList<Stack>();
        for (int i = 0; i < 400; i++) items.add(new Stack("k" + i % 100, "id" + i, "item", 1 + i % 37, false));
        var holdings = Map.of(INVENTORY, new Holding(1, items, null));
        for (int i = 0; i < 100; i++) NetWorth.compute(holdings, cache, false, true, 5);
        assertEquals(100, fake.calls);
        long start = System.nanoTime();
        for (int i = 0; i < 500; i++) assertTrue(NetWorth.compute(holdings, cache, false, true, 5).total() > 0);
        System.out.println("400 stacks ns per compute " + (System.nanoTime() - start) / 500);
        assertEquals(100, fake.calls);
        cache.reset("auto", "");
        NetWorth.compute(holdings, cache, false, true, 5);
        assertEquals(200, fake.calls);
    }
}
