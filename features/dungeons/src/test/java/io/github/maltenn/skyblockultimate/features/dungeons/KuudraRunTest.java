package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.KuudraCues.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KuudraRunTest {
    private static final TickClock.Reading ZERO = new TickClock.Reading(0, TickClock.Source.SERVER);
    private final KuudraRun run = new KuudraRun(0, ZERO);

    @Test
    void tierDeadlineAndExpiry() {
        assertTrue(run.valid(0, 0, false));
        assertFalse(run.valid(100, 0, true));
        assertFalse(run.valid(10000, 0, false));
        assertFalse(run.valid(10001, 5, false));
        assertTrue(run.valid(4000, 4, false));
        assertEquals(4000, run.elapsed(4000));
        assertTrue(run.valid(5000, 0, true));
        assertFalse(run.valid(6000, 5, false));
        assertFalse(run.valid(1800000, 4, true));
    }

    @Test
    void observedSkipsLeaveGaps() {
        for (int tier : new int[]{4, 5}) {
            var attempt = new KuudraRun(0, ZERO);
            attempt.valid(0, tier, false);
            attempt.advance(500, STUN, ZERO);
            attempt.advance(1000, SUPPLIES, ZERO);
            attempt.advance(1500, STUN, ZERO);
            attempt.advance(2000, READY, ZERO);
            attempt.advance(3000, LAIR, ZERO);
            attempt.advance(4000, DOWN, ZERO);
            assertEquals(0, attempt.marks[2]);
            assertEquals(0, SplitRecords.segment(attempt.marks, 3));
            assertEquals(4000, attempt.last());
            assertEquals(-1, attempt.tickSeconds(3));
            if (tier == 5) assertEquals(1000, SplitRecords.segment(attempt.marks, 4));
        }
    }

    @Test
    void repeatedAndEarlierCues() {
        run.valid(0, 5, false);
        run.advance(1000, READY, ZERO);
        run.advance(2000, STUN, ZERO);
        run.advance(3000, STUN, ZERO);
        run.advance(4000, READY, ZERO);
        assertArrayEquals(new long[]{0, 1000, 2000, 0, 0}, run.marks);
    }

    @Test
    void deliveryFallback() {
        for (int order = 0; order < 3; order++) {
            var attempt = new KuudraRun(0, ZERO);
            attempt.valid(0, 2, false);
            attempt.delivered(1000, new TickClock.Reading(18, TickClock.Source.SERVER));
            attempt.delivered(1500, ZERO);
            attempt.advance(2000, order == 0 ? SUPPLIES : order == 1 ? READY : null, ZERO);
            if (order == 2) assertEquals(0, attempt.index);
            attempt.advance(4000, null, ZERO);
            attempt.advance(4100, SUPPLIES, ZERO);
            assertEquals(order == 0 ? 2000 : 1000, attempt.marks[0]);
            assertEquals(order == 1 ? 2 : 1, attempt.index);
            if (order != 0) assertEquals(.9, attempt.tickSeconds(0), .001);
        }
    }

    @Test
    void projectionNeedsOnlyCurrentAndFutureBests() {
        run.valid(0, 1, false);
        long[] times = {0, 2000, 1000};
        assertEquals(0, run.pace(500, times));
        run.advance(1000, SUPPLIES, ZERO);
        assertEquals(4000, run.pace(1500, times));
        assertEquals(5000, run.pace(4000, times));
        times[2] = 0;
        assertEquals(0, run.pace(4000, times));
    }
}
