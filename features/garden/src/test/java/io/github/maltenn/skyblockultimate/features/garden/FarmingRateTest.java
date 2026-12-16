package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FarmingRateTest {
    private static final Instant T0 = Instant.parse("2026-12-14T12:00:00Z");

    private static Optional<SkyblockItem> hoe(long counter) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"mined_crops\":" + counter + "}"),
                "Euclid's Wheat Hoe", List.of("LEGENDARY HOE"), 1);
    }

    @Test
    void cropsPerSecondFromTheToolCounter() {
        FarmingRate farming = new FarmingRate();
        farming.onHeld(hoe(1_000), T0);
        for (int s = 1; s <= 10; s++) {
            farming.onHeld(hoe(1_000 + 20L * s), T0.plusSeconds(s));
        }
        assertEquals(20.0, farming.rate(T0.plusSeconds(10)), 0.01);
        assertEquals(Optional.of("Wheat"), hoe(0).flatMap(FarmingRate::crop).map(FarmingRate.Crop::name));
    }

    @Test
    void theProfitCountsAtThePickedPriceSource() {
        FixedPrices prices = new FixedPrices().npc("WHEAT", 6).bazaar("WHEAT", 7, 5.5);
        assertEquals(5.5, FarmingRate.price(prices, "WHEAT", "insta_sell").getAsDouble());
        assertEquals(7, FarmingRate.price(prices, "WHEAT", "sell_order").getAsDouble());
        assertEquals(6, FarmingRate.price(prices, "WHEAT", "npc").getAsDouble());
        // Not on the Bazaar: the NPC price; nowhere: nothing.
        assertEquals(6, FarmingRate.price(new FixedPrices().npc("WHEAT", 6), "WHEAT", "sell_order").getAsDouble());
        assertTrue(FarmingRate.price(prices, "NOTHING", "insta_sell").isEmpty());
    }

    @Test
    void aClickCyclesThePriceSource() {
        assertEquals("sell_order", FarmingRate.next("insta_sell"));
        assertEquals("npc", FarmingRate.next("sell_order"));
        assertEquals("insta_sell", FarmingRate.next("npc"));
        assertEquals(Optional.of("wheat"), hoe(0).flatMap(FarmingRate::crop).map(FarmingRate.Crop::icon));
    }
}
