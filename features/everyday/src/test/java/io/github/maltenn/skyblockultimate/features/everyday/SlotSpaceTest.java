package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.SlotSpace.Alert.FULL;
import static io.github.maltenn.skyblockultimate.features.everyday.SlotSpace.Alert.LOW;
import static io.github.maltenn.skyblockultimate.features.everyday.SlotSpace.Alert.NONE;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SlotSpaceTest {
    private final SlotSpace space = new SlotSpace(new SlotSpace.Config(3, 2, 500, 30_000, true));

    @Test
    void settlesFromFirstLowReading() {
        assertEquals(NONE, space.observe(5, 0));
        assertEquals(NONE, space.observe(3, 100));
        assertTrue(space.low());
        assertEquals(NONE, space.observe(2, 599));
        assertEquals(100L, space.pendingSince());
        assertEquals(LOW, space.settle(600));
        assertNull(space.pendingSince());
        assertEquals(NONE, space.settle(601));
    }

    @Test
    void needsBothMarginAndCooldown() {
        space.observe(3, 0);
        assertEquals(LOW, space.settle(500));
        space.observe(4, 31_000);
        space.observe(3, 32_000);
        assertEquals(NONE, space.settle(32_500));
        space.observe(5, 33_000);
        assertTrue(space.cleared());
        space.observe(3, 34_000);
        assertEquals(LOW, space.settle(34_500));
        space.observe(5, 35_000);
        space.observe(3, 36_000);
        assertEquals(NONE, space.settle(36_500));
    }

    @Test
    void transientStackCancelsTimer() {
        space.observe(5, 0);
        space.observe(3, 100);
        assertEquals(NONE, space.observe(5, 550));
        assertNull(space.pendingSince());
        assertEquals(NONE, space.settle(600));
    }

    @Test
    void escalationHasIndependentTimerMarginAndCooldown() {
        space.observe(3, 0);
        assertEquals(LOW, space.settle(500));
        space.observe(0, 600);
        space.observe(1, 800);
        assertEquals(NONE, space.settle(1100));
        assertEquals(NONE, space.observe(0, 1200));
        assertEquals(FULL, space.settle(1700));
        space.observe(2, 2000);
        space.observe(0, 2500);
        assertEquals(NONE, space.settle(3000));
        space.observe(1, 32_000);
        space.observe(0, 33_000);
        assertEquals(NONE, space.settle(33_500));
        space.observe(2, 34_000);
        assertFalse(space.cleared());
        space.observe(0, 35_000);
        assertEquals(FULL, space.settle(35_500));
    }

    @Test
    void firstDueReadingAtZeroReplacesLow() {
        space.observe(3, 0);
        space.observe(0, 400);
        assertEquals(FULL, space.settle(500));
        assertTrue(space.full());
        space.observe(2, 1000);
        assertEquals(NONE, space.settle(1500));
    }

    @Test
    void optionalEscalationAndZeroThreshold() {
        var simple = new SlotSpace(new SlotSpace.Config(3, 2, 0, 0, false));
        assertEquals(LOW, simple.observe(0, 0));
        simple.observe(2, 10);
        assertEquals(NONE, simple.observe(0, 20));
        var exact = new SlotSpace(new SlotSpace.Config(0, 2, 0, 0, true));
        assertEquals(NONE, exact.observe(1, 0));
        assertFalse(exact.low());
        assertEquals(FULL, exact.observe(0, 1));
    }

    @Test
    void resetForgetsCountArmingAndCooldown() {
        space.observe(0, 0);
        assertEquals(FULL, space.settle(500));
        space.reset();
        assertEquals(-1, space.empty());
        assertFalse(space.low());
        assertFalse(space.full());
        assertEquals(NONE, space.observe(0, 600));
        assertEquals(FULL, space.settle(1100));
    }
}
