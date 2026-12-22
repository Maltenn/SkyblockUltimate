package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionCosts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class MinionCostsTest {
    private final FixedPrices prices = new FixedPrices().bazaar("A", 10, 8).lowestBin("A", 12).lowestBin("B", 20);

    @Test
    void sourcesAndMissingPrices() {
        assertEquals(20, cost("A", 2, prices, "insta_buy").orElseThrow());
        assertEquals(16, cost("A", 2, prices, "buy_order").orElseThrow());
        assertEquals(24, cost("A", 2, prices, "bin").orElseThrow());
        assertEquals(40, cost("B", 2, prices, "insta_buy").orElseThrow());
        assertEquals(0, cost("", 0, prices, "bin").orElseThrow());
        assertTrue(cost("", 1, prices, "insta_buy").isEmpty());
    }
}
