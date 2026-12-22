package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TickClock.Source.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import org.junit.jupiter.api.Test;

class HeartbeatClockTest {
    private final TickClock clock = new TickClock();
    private long count, now, world = 1000;

    private void beats(int n, long millisEach) {
        for (int i = 0; i < n; i++) {
            now += millisEach;
            clock.accept(new ServerHeartbeat(++count, now), now);
        }
    }

    /** A closed one-second window: {@code beats} heartbeats in it, {@code ticks} on the world clock. */
    private void second(int beats, int ticks) {
        world += ticks;
        clock.accept(new ConnectionSample(now, 1000, beats, null, 10L, null, null, world, now,
                null, null, 0, false), now);
    }

    @Test
    void countsEveryTickFromTheAnchorThroughLagAndStalls() {
        beats(5, 50);
        long anchor = now;
        assertEquals(new TickClock.Reading(0, EXACT), clock.since(anchor, now));
        beats(7, 137);
        assertEquals(new TickClock.Reading(7, EXACT), clock.since(anchor, now));
        now += 5000;
        assertEquals(new TickClock.Reading(7, EXACT), clock.since(anchor, now), "a stall is not time");
        beats(3, 1);
        assertEquals(new TickClock.Reading(10, EXACT), clock.since(anchor, now), "caught up at once");
        assertEquals(now - anchor - 500, clock.lagMillis(anchor, now).orElseThrow());
        assertEquals(10, clock.ticksBetween(anchor, now).orElseThrow());
        assertEquals(0, clock.resyncs());
    }

    @Test
    void neverClaimsExactWithoutHavingCountedFromTheAnchor() {
        assertEquals(CLIENT, clock.since(0, 0).source(), "no heartbeat yet: the hook may be missing");
        beats(4, 50);
        assertEquals(CLIENT, clock.since(0, now).source(), "started counting too late");
        assertEquals(CLIENT, clock.since(now - 60, now).source(), "a heartbeat since the anchor is lost");
        long anchor = now;
        assertEquals(EXACT, clock.since(anchor, now).source());
        count += 2;
        beats(1, 50);
        assertEquals(CLIENT, clock.since(anchor, now).source(), "two were missed");
        long next = now;
        assertEquals(EXACT, clock.since(next, now).source());
        count = 0;
        beats(1, 50);
        assertEquals(CLIENT, clock.since(next, now).source(), "a new connection counts from one");
    }

    @Test
    void clearDropsTheAnchorButKeepsTheCount() {
        beats(3, 50);
        long anchor = now;
        clock.since(anchor, now);
        beats(2, 50);
        clock.clear();
        assertEquals(CLIENT, clock.since(anchor, now).source());
        assertEquals(new TickClock.Reading(0, EXACT), clock.since(now, now));
    }

    @Test
    void fallsBackWhenHeartbeatsStopWhileTheWorldRunsOn() {
        beats(1, 50);
        for (int i = 0; i < 3; i++) {
            beats(20, 50);
            second(20, 20);
        }
        long anchor = now;
        assertEquals(EXACT, clock.since(anchor, now).source());
        beats(20, 50);
        second(20, 20);
        assertEquals(new TickClock.Reading(20, EXACT), clock.since(anchor, now));
        for (int i = 0; i < 4; i++) {
            now += 1000;
            second(0, 20);
        }
        assertEquals(new TickClock.Reading(100, SERVER), clock.since(anchor, now));
        beats(20, 50);
        second(20, 20);
        assertNotEquals(EXACT, clock.since(now, now).source(), "not trusted again after one good second");
        for (int i = 0; i < 12; i++) {
            beats(20, 50);
            second(20, 20);
        }
        assertEquals(EXACT, clock.since(now, now).source());
    }

    @Test
    void aSlowServerOrAWarpIsNoReasonForDistrust() {
        beats(1, 50);
        for (int i = 0; i < 30; i++) {
            beats(9, 111);
            second(9, 9);
        }
        world += 500_000;
        second(0, 0);
        long anchor = now;
        assertEquals(EXACT, clock.since(anchor, now).source());
        beats(9, 111);
        second(9, 9);
        assertEquals(new TickClock.Reading(9, EXACT), clock.since(anchor, now));
    }
}
