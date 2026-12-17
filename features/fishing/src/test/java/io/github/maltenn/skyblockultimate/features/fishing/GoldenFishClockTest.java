package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.fishing.GoldenFishClock.Limits;
import io.github.maltenn.skyblockultimate.features.fishing.GoldenFishClock.State;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoldenFishClockTest {
    private final GoldenFishClock clock = new GoldenFishClock();
    private final Instant start = Instant.EPOCH;
    private final Limits limits = new Limits(480, 720, 180, 60);

    @Test
    void inclusiveWindow() {
        assertEquals(State.IDLE, clock.state(start, limits));
        clock.cast(start);
        check(0, State.WAITING, 480, 720, 0);
        check(480, State.WINDOW, 0, 240, 0);
        check(600, State.WINDOW, 0, 120, 50);
        check(720, State.WINDOW, 0, 0, 100);
        check(780, State.OVERDUE, 0, 0, 100);
        assertEquals(new Limits(420, 660, 180, 60), Limits.adjusted(8, 12, 2, 30, 180, 60));
        assertEquals(480, new Limits(480, 30, 180, 60).latest());
        Limits zero = Limits.adjusted(8, 12, 10, 120, 180, 60);
        assertEquals(0, zero.earliest());
        assertEquals(0, zero.latest());
        assertEquals(100, clock.windowShare(start, zero));
    }

    private void check(long age, State state, long earliest, long latest, long share) {
        Instant now = start.plusSeconds(age);
        assertEquals(state, clock.state(now, limits));
        assertEquals(age, clock.elapsed(now));
        assertEquals(earliest, clock.earliestIn(now, limits));
        assertEquals(latest, clock.latestIn(now, limits));
        assertEquals(share, clock.windowShare(now, limits));
    }

    @Test
    void recastingExtendsDeadlineOnly() {
        clock.cast(start);
        clock.cast(start.plusSeconds(170));
        assertFalse(clock.expire(start.plusSeconds(349), limits));
        assertEquals(349, clock.elapsed(start.plusSeconds(349)));
        Instant late = start.plusSeconds(170 + 361);
        assertTrue(clock.expire(late, limits));
        assertFalse(clock.expire(late, limits));
        assertEquals(State.IDLE, clock.state(late, limits));
    }

    @Test
    void hookRefreshesDespawnAndCatchRestarts() {
        clock.cast(start);
        Instant spawn = start.plusSeconds(520);
        clock.spawned(spawn);
        assertEquals(State.SPAWNED, clock.state(spawn, limits));
        assertFalse(clock.expire(spawn, limits));
        assertEquals(60, clock.despawnIn(spawn, limits));
        Instant hook = spawn.plusSeconds(40);
        assertEquals(20, clock.despawnIn(hook, limits));
        clock.hooked(hook);
        assertEquals(60, clock.despawnIn(hook, limits));
        assertEquals(1, clock.hooks());
        clock.weak(hook);
        assertEquals(State.WEAK, clock.state(hook, limits));
        clock.caught(hook);
        assertEquals(520, clock.lastWait());
        assertEquals(0, clock.elapsed(hook));
        assertEquals(0, clock.hooks());
        assertEquals(180, clock.castLeft(hook, limits));
    }

    @Test
    void missedStartAndRollingHistory() {
        clock.spawned(start);
        assertTrue(clock.waits().isEmpty());
        assertEquals(60, clock.despawnIn(start, limits));
        Instant now = start;
        for (long i = 1; i <= 6; i++) {
            clock.escaped(now);
            assertEquals(State.WAITING, clock.state(now, limits));
            now = now.plusSeconds(i);
            clock.spawned(now);
        }
        assertEquals(List.of(6L, 5L, 4L, 3L, 2L), clock.waits());
    }
}
