package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import static io.github.maltenn.skyblockultimate.features.items.ChronoFrameTest.*;
import org.junit.jupiter.api.Test;

class UltraGoalTest {
    @Test void goalForPlayedStake() {
        var goals = new ChronoGoal(menu(item(1, "book", "Supreme", false, "Series of 5:", "Series of 6:"),
                item(2, "paper", "Tier: Metaphysical", false, "Chain of 8:")), UltraPatterns.GOAL);
        assertEquals(6, goals.goal(SuperpairsTier.SUPREME));
        assertEquals(8, goals.goal(SuperpairsTier.METAPHYSICAL));
        assertFalse(goals.observed(SuperpairsTier.TRANSCENDENT));
        assertEquals(7, Ultrasequencer.fallback(SuperpairsTier.TRANSCENDENT));
        assertEquals(9, Ultrasequencer.fallback(SuperpairsTier.METAPHYSICAL));
    }
}
