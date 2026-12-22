package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.combat.MatriarchClock.State;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class MatriarchClockTest {
    private static final Instant RESET = Instant.parse("2026-03-09T00:00:00Z");

    @Test
    void easternEveningSurvivesBothClockChanges() {
        assertEquals(RESET, MatriarchClock.nextReset(RESET.minusSeconds(60)));
        assertEquals(RESET.plusSeconds(86400), MatriarchClock.nextReset(RESET.plusSeconds(60)));
        assertEquals(RESET, MatriarchClock.nextReset(Instant.parse("2026-03-08T01:00:00Z")));
        assertEquals(Instant.parse("2026-11-02T01:00:00Z"),
                MatriarchClock.nextReset(Instant.parse("2026-11-01T00:00:00Z")));
    }

    @Test
    void resetAndCooldownAreIndependentAndPersist() {
        Instant start = RESET.minusSeconds(30);
        var clock = MatriarchClock.restore("broken", start);
        assertEquals(State.UNKNOWN, clock.state());
        clock.collect(3);
        clock.clear(start);
        clock = MatriarchClock.restore(clock.save(), start);
        assertEquals(3, clock.today());
        assertEquals(State.CLEARED, clock.state());
        assertNull(clock.advance(RESET.minusMillis(1)));
        assertEquals("reset", clock.advance(RESET));
        assertEquals(0, clock.today());
        assertEquals(State.READY, clock.state());
        assertNull(clock.advance(RESET));
        clock.clear(RESET);
        clock.enter();
        assertEquals(State.READY, clock.state());
        clock.die(RESET, 10);
        clock = MatriarchClock.restore(clock.save(), RESET.plusSeconds(599));
        assertEquals(State.COOLDOWN, clock.state());
        assertEquals("cooldown", clock.advance(RESET.plusSeconds(600)));
        assertEquals(State.READY, clock.state());
        clock.die(RESET, 1);
        clock.enter();
        assertEquals(0, clock.remaining(RESET));
        assertEquals(State.READY, clock.state());
    }
}
