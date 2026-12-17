package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionCosts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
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

    @Test
    void ranksOnlyCurrentCrafts() {
        var learned = Map.of("Z", new Requirement("Z", 2, "A", "a", 2, 1),
                "M", new Requirement("M", 2, "B", "b", 1, 1),
                "A", new Requirement("A", 2, "", "unknown", 1, 1),
                "X", new Requirement("X", 12, "A", "a", 1, 1),
                "Y", new Requirement("Y", 2, "A", "a", 1, 1));
        var next = Map.of("Z", 2, "M", 2, "A", 2, "X", 12, "Y", 3);
        var ranked = rank(learned, next, prices, "insta_buy", 5);
        assertEquals(List.of("M", "Z", "A"), ranked.stream().map(q -> q.requirement().minion()).toList());
        assertTrue(ranked.getLast().coins().isEmpty());
        assertEquals(ranked.subList(0, 1), rank(learned, next, prices, "insta_buy", 1));
    }
}
