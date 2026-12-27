package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ShopTradeTest.*;

class ShopPricerTest {
    private final FixedPrices prices = new FixedPrices();
    private final ShopPricer instant = new ShopPricer(prices, "instant", 125, .01);
    private final ShopPricer offer = new ShopPricer(prices, "offer", 125, .01);

    @Test
    void bazaarAndFallback() {
        prices.bazaar("A", 200, 100).npc("A", 500).npc("B", 50);
        assertEquals(98.75, instant.unitNet("A").orElseThrow());
        assertEquals(197.5, offer.unitNet("A").orElseThrow());
        assertEquals(50, instant.unitNet("B").orElseThrow());
        assertTrue(instant.unitNet("C").isEmpty());
        prices.bazaar("C", 100, 0).npc("C", 40);
        assertTrue(instant.unitNet("C").isEmpty());
    }

    @Test
    void auction() {
        prices.lowestBin("A", 200000).averageBin("A", 300000, 500000);
        assertEquals(net(200000), instant.unitNet("A").orElseThrow());
        assertEquals(net(300000), offer.unitNet("A").orElseThrow());
        prices.lowestBin("A", 400000);
        assertEquals(net(300000), instant.unitNet("A").orElseThrow());
    }

    private long net(long price) {
        return ListingQuote.quote(OptionalDouble.of(price + 1), OptionalDouble.empty(), OptionalDouble.empty(),
                1, true, false, "exact", 0, .01).net();
    }

    @Test
    void stackAndOpportunityCost() {
        prices.npc("A", 1000).name("B", "Candy");
        var trade = ShopTrade.read(item("{\"id\":\"A\"}", "A", 4, "Candy x10", "100 Coins"),
                prices::idForName).orElseThrow();
        assertTrue(instant.quote(trade).profit().isEmpty());
        prices.bazaar("B", 120, 100);
        var q = instant.quote(trade);
        assertEquals(4000, q.value().orElseThrow());
        assertEquals(390, q.perUnit().orElseThrow().coins());
        assertEquals(2912.5, q.profit().orElseThrow());
    }

    @Test
    void theOnlyCostWithoutAPriceGetsTheRest() {
        prices.npc("A", 1000).name("B", "Candy").npc("B", 10);
        var one = ShopTrade.read(trade("A", "A", "Candy x10", "100 Coins", "Token x4"), prices::idForName).orElseThrow();
        var per = instant.quote(one).perUnit().orElseThrow();
        assertEquals("Token", per.name());
        assertEquals(200, per.coins());
        assertTrue(per.sells().isEmpty() && instant.quote(one).profit().isEmpty());
        var two = ShopTrade.read(trade("A", "A", "Token x4", "Ticket x2"), prices::idForName).orElseThrow();
        assertTrue(instant.quote(two).perUnit().isEmpty());
    }

    @Test
    void theSoulboundCurrencyGetsTheRestThoughAnNpcBuysIt() {
        prices.npc("A", 1000).name("B", "Candy").npc("B", 10).name("T", "Treat").npc("T", 5);
        var pricer = new ShopPricer(prices, "instant", 125, .01, "T"::equals);
        var both = ShopTrade.read(trade("A", "A", "Candy x10", "100 Coins", "Treat x4"), prices::idForName).orElseThrow();
        var q = pricer.quote(both);
        assertEquals(new ShopPricer.PerUnit("Treat", 200, OptionalDouble.of(5), true), q.perUnit().orElseThrow());
        assertEquals(780, q.profit().orElseThrow());
        assertTrue(instant.quote(both).perUnit().isEmpty());
        // Another cost without a price: what is left for a treat is unknown.
        var open = ShopTrade.read(trade("A", "A", "Token x2", "Treat x4"), prices::idForName).orElseThrow();
        assertEquals("Token", pricer.quote(open).perUnit().orElseThrow().name());
    }

    @Test
    void copperAndUnreadable() {
        prices.npc("A", 350000);
        var q = instant.quote(ShopTrade.read(trade("A", "A", "250 Copper"), prices::idForName).orElseThrow());
        assertTrue(q.profit().isEmpty());
        assertEquals(1400, q.perUnit().orElseThrow().coins());
        assertTrue(q.perUnit().orElseThrow().sells().isEmpty());
        var broken = instant.quote(ShopTrade.read(trade("A", "A", "???", "1 Coin"), prices::idForName).orElseThrow());
        assertTrue(broken.profit().isEmpty());
    }
}
