package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ServerClockTest {
    private final ServerClock clock = new ServerClock();

    @Test
    void interpolatesAcrossOriginsAndProjectsToChat() {
        assertTrue(clock.ticksBetween(1, 2).isEmpty());
        clock.accept(12000, 40L, 11900L, 5, 1000, 1000, true);
        clock.accept(13000, 60L, 12900L, 5, 1000, 2000, false);
        assertEquals(15, clock.ticksBetween(1250, 2000).orElseThrow(), .001);
        clock.accept(14000, 70L, 13900L, 5, 1000, 3000, false);
        assertEquals(10, clock.ticksBetween(1900, 2900).orElseThrow(), .001);
    }

    @Test
    void beatsRequireCoverage() {
        clock.accept(100, null, null, 20, 1000, 1000, true);
        clock.accept(1100, null, null, 10, 1000, 2000, false);
        assertEquals(15, clock.ticksBetween(500, 1500).orElseThrow());
        assertTrue(clock.ticksBetween(500, 2100).isEmpty());
        clock.accept(2100, null, null, null, 1000, 3000, true);
        assertTrue(clock.ticksBetween(500, 1500).isEmpty());
    }

    @Test
    void warpsInvalidateSpan() {
        for (long next : new long[]{10, 999999}) {
            clock.accept(0, 40L, 0L, null, 0, 0, true);
            clock.accept(1000, next, 1000L, 20, 1000, 1000, false);
            assertTrue(clock.ticksBetween(0, 1000).isEmpty());
        }
    }
}
