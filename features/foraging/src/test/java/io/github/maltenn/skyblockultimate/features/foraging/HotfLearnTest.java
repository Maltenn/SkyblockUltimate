package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HotfLearnTest {
    private HotfPerk rank(int level, long price) {
        return HotfPerk.read("Collector", List.of("Level " + level + "/50", "Cost: " + price + " Forest Whispers"));
    }

    @Test
    void distinctTargetsConfirmAndConflictInvalidates() {
        assertEquals(HotfLearn.EMPTY, HotfLearn.EMPTY.observe(rank(0, 8)));
        var first = HotfLearn.EMPTY.observe(rank(1, 9));
        assertEquals(Optional.of(2.0), first.exponent());
        assertEquals("learned_once", first.observe(rank(1, 9)).confidence());
        var second = HotfLearn.restore(first.saved()).observe(rank(2, 16));
        assertEquals("learned", second.confidence());
        assertEquals(second, HotfLearn.restore(second.saved()));
        var conflict = second.observe(rank(3, 26));
        assertTrue(conflict.mismatch());
        assertTrue(conflict.exponent().isEmpty());
        assertEquals(conflict, conflict.observe(rank(3, 26)));
    }
}
