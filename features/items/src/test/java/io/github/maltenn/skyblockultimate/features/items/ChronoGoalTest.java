package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.items.ChronoFrameTest.*;

class ChronoGoalTest {
    @Test void lastLineOfPlayedTierOnly() {
        var goals = new ChronoGoal(menu(item(1, "clock", "High Stakes", false, "Chain of 5:", "Chain of 7:"),
                item(2, "clock", "Other", false, "Tier: Grand", "Chain of 8:"),
                item(3, "clock", "Highest", false, "Chain of 12:")));
        assertEquals(7, goals.goal(SuperpairsTier.HIGH));
        assertEquals(8, goals.goal(SuperpairsTier.GRAND));
        assertEquals(9, goals.goal(SuperpairsTier.SUPREME));
        assertFalse(goals.observed(SuperpairsTier.SUPREME));
        assertEquals(12, goals.goal(SuperpairsTier.METAPHYSICAL));
    }
}
