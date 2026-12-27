package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.foraging.CouponReadTest.*;
import static org.junit.jupiter.api.Assertions.*;

class CouponRatesTest {
    private final FixedPrices prices = new FixedPrices().bazaar("AGATHA_COUPON", 160, 90)
            .bazaar("TREAT", 1200, 1000).name("TALISMAN", "Moonglade Talisman");
    private final CouponRead page = read(item("TREAT", "Treat", 2, "Cost", "Agatha's Coupon x20", "Click to buy!"));

    private CouponRates quote(CouponRead shop, boolean offer, long count) {
        return CouponRates.price(shop, prices, offer, 125, .01, count < 0 ? OptionalLong.empty() : OptionalLong.of(count));
    }

    @Test void stackAndTaxAgainstSelling() {
        var instant = quote(page, false, 40);
        assertEquals(98.75, instant.best().orElseThrow().rate().orElseThrow());
        assertEquals(88.875, instant.sell().orElseThrow());
        var offer = quote(page, true, 40);
        assertEquals(118.5, offer.best().orElseThrow().rate().orElseThrow());
        assertEquals(158, offer.sell().orElseThrow());
    }

    @Test void acquisitionCostAndAuctionCap() {
        var ring = read(item("RING", "Ring", 1, "Costs", "30 Agatha's Coupon", "Moonglade Talisman", "300 Coins"));
        prices.lowestBin("RING", 12000).averageBin("RING", 9000, 8000);
        var missing = quote(ring, false, 30);
        assertTrue(missing.best().isEmpty());
        assertEquals("Moonglade Talisman", missing.rows().getFirst().missing());
        prices.lowestBin("TALISMAN", 3000);
        assertEquals(187, quote(ring, true, 30).best().orElseThrow().rate().orElseThrow());
        prices.bazaar("TALISMAN", 9000, 30).lowestBin("RING", 8700);
        var loss = quote(ring, false, 30).best().orElseThrow();
        assertEquals(List.of("Resale ×1 · 8,613", "Price · 30 coupons", "Coins · −300",
                "Moonglade Talisman ×1 · −9,000", "Profit per purchase · −687", "Profit per coupon · −22.9"),
                loss.breakdown());
        assertTrue(loss.auction());
        assertEquals(-22.9, loss.rate().orElseThrow());
        assertFalse(loss.affordable());
        prices.valuation(Valuation.NPC).npc("RING", 2100).npc("TALISMAN", 300);
        var npc = quote(ring, true, 30);
        assertEquals(50, npc.best().orElseThrow().rate().orElseThrow());
        assertTrue(npc.sell().isEmpty());
        assertFalse(npc.best().orElseThrow().auction());
    }

    @Test void feesDecideBetweenAuctionAndBazaar() {
        // Listed for 10.1M an auction reward looks better than 10M on the Bazaar, but fees leave 9.797M.
        prices.lowestBin("RELIC", 10_100_000).bazaar("CORE", 11_000_000, 10_000_000);
        var rates = quote(read(item("RELIC", "Relic", 1, "Cost", "Agatha's Coupon x100", "Click to buy!"),
                item("CORE", "Core", 1, "Cost", "Agatha's Coupon x100", "Click to buy!")), false, 100);
        assertEquals("Core", rates.best().orElseThrow().name());
        assertEquals(97_970, rates.rows().getLast().rate().orElseThrow(), 1e-6);
    }

    @Test void aStackIsListedAsOne() {
        prices.lowestBin("RELIC", 6_000_000);
        var rates = quote(read(item("RELIC", "Relic", 2, "Cost", "Agatha's Coupon", "Click to buy!")), false, 1);
        assertEquals(11_640_000, rates.best().orElseThrow().rate().orElseThrow(), 1e-6);
    }

    @Test void affordabilityRequiresSnapshotAndTradePrompt() {
        assertEquals(0, quote(page, false, -1).rows().getFirst().need());
        assertEquals(15, quote(page, false, 5).rows().getFirst().need());
        assertEquals(2, quote(page, false, 59).rows().getFirst().buys());
        var both = read(item("TREAT", "Locked", 3, "Cost", "20x Agatha's Coupon", "You can't afford this upgrade!"),
                page.trades().getFirst().item());
        var rates = quote(both, false, 40);
        assertEquals(1, rates.affordable());
        assertEquals("Locked", rates.best().orElseThrow().name());
        assertEquals("Treat", rates.affordableBest().orElseThrow().name());
    }

    @Test void slowOnlyBeyondBookDepthOrDailyDemand() {
        prices.bazaarBook("TREAT", new BazaarBook(List.of(new BazaarBook.Level(1000, 1, 1),
                new BazaarBook.Level(900, 3, 1)), List.of(), 700, 42, Instant.EPOCH));
        assertFalse(quote(page, false, 40).rows().getFirst().slow());
        assertTrue(quote(page, false, 60).rows().getFirst().slow());
        assertFalse(quote(page, true, 60).rows().getFirst().slow());
        assertTrue(quote(page, true, 80).rows().getFirst().slow());
        assertFalse(quote(page, true, -1).rows().getFirst().slow());
    }

    @Test void onlyNamedShardAndUnboundRewards() {
        prices.bazaar("ATTRIBUTE_SHARD", 5000, 4000).bazaar("SHARD_CINDER_BAT", 1000, 800)
                .bazaar("SHARD_FIG_SHARPENING", 9000, 8000);
        var shop = read(item("ATTRIBUTE_SHARD", "Fig Sharpening", 1, "Cost", "Agatha's Coupon"),
                item("ATTRIBUTE_SHARD", "Cinderbat Shard", 1, "Cost", "Agatha's Coupon"),
                item("TREAT", "Bound", 1, "* Co-op Soulbound *", "Cost", "Agatha's Coupon"),
                item("UPGRADE", "Upgrade", 1, "Cost", "Agatha's Coupon"));
        var rates = quote(shop, false, 20);
        assertEquals(3, rates.noResale());
        assertEquals(790, rates.best().orElseThrow().rate().orElseThrow());
    }
}
