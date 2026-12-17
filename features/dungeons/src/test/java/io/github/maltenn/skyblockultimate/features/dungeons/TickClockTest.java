package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TickClock.Source.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import org.junit.jupiter.api.Test;

class TickClockTest {
    private final TickClock clock = new TickClock();

    private void sample(long now, Long world, Integer beats, Long age, boolean fresh) {
        long at = now + 500000;
        clock.accept(new ConnectionSample(at, 1000, beats, null, age, null, null, world, at,
                null, null, 0, fresh), now);
    }

    @Test
    void slowWorldAndLongPhase() {
        sample(0, 300L, null, null, true);
        for (int i = 1; i <= 90; i++) {
            sample(i * 1000, 300L + 10 * i, null, null, false);
            assertEquals(new TickClock.Reading(10 * i, SERVER), clock.since(0, i * 1000));
            assertEquals(500 * i, clock.lagMillis(0, i * 1000).orElseThrow());
        }
        sample(91000, 10L, null, null, true);
        assertEquals(CLIENT, clock.since(0, 91000).source());
    }

    @Test
    void projectsClosedBeatsThenStopsAtLastHeartbeat() {
        sample(1000, null, 10, 10L, false);
        assertEquals(new TickClock.Reading(20, PROJECTED), clock.since(0, 1500));
        sample(2000, null, 10, 500L, false);
        assertEquals(15, clock.since(0, 2200).ticks());
        assertEquals(1, clock.resyncs());
        assertEquals(15, clock.since(0, 2500).ticks());
        assertEquals(1, clock.resyncs());
    }

    @Test
    void noDataExpiryAndBackwardsTime() {
        assertEquals(new TickClock.Reading(10, CLIENT), clock.since(0, 500));
        assertTrue(clock.lagMillis(0, 500).isEmpty());
        assertEquals(10, clock.since(0, -10).ticks());
        sample(1000, null, 12, null, false);
        assertEquals(PROJECTED, clock.since(0, 3000).source());
        assertEquals(CLIENT, clock.since(0, 3001).source());
    }
}
