package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScathaClockTest {
    @Test
    void countdownRestartAndClear() {
        var clock = new ScathaClock();
        clock.onSpawnLine(0);
        assertEquals(30, clock.left(0));
        assertEquals(1, clock.left(29999));
        assertTrue(clock.ready(30000));
        assertEquals(0, clock.left(40000));
        clock.cooldownSeconds(12);
        clock.onSpawnLine(41000);
        clock.onSpawnLine(42000);
        assertEquals(12, clock.left(42000));
        assertTrue(clock.expired(45000));
        clock.clear();
        assertFalse(clock.pending());
        assertFalse(clock.ready(60000));
        assertEquals(0, clock.left(60000));
    }
}
