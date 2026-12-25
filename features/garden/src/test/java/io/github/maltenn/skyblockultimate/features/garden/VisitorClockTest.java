package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VisitorClockTest {
    private final VisitorClock clock = new VisitorClock();
    private long now = 1_000;

    private boolean tick(long seconds, double speed) {
        now += seconds * 1000;
        return clock.tick(now, speed);
    }

    @Test
    void learnsTheWaitAndThePlaces() {
        clock.read(3, 60, false, now);
        tick(1, 0);
        assertEquals(-1, clock.fullIn(), "neither the wait nor the places are known yet");
        clock.read(4, 600, false, now);
        clock.read(5, -1, true, now);
        assertEquals(600, clock.interval());
        assertEquals(5, clock.places());
        assertEquals(600, clock.behindIn());
        clock.read(3, 300, false, now);
        assertEquals(-1, clock.behindIn());
        assertEquals(900, clock.fullIn());
        tick(1, 20);
        assertEquals(300, clock.fullIn(), "twenty blocks a second make three seconds out of one");
    }

    @Test
    void sayOnceWhenSomebodyIsDueBehindAFullQueue() {
        clock.learn(600, 5);
        clock.read(4, 5, false, now);
        clock.read(5, -1, true, now);
        assertFalse(tick(599, 0));
        assertEquals(1, clock.behindIn());
        assertTrue(tick(2, 0));
        assertEquals(0, clock.behindIn());
        assertFalse(tick(2, 0));
    }

    @Test
    void everyPestTakesHalfAMinuteOff() {
        clock.learn(600, 5);
        clock.read(4, 5, false, now);
        clock.read(5, -1, true, now);
        clock.pestKilled();
        clock.pestKilled();
        assertFalse(tick(1, 0));
        assertEquals(539, clock.behindIn());
        assertFalse(tick(1, 0));
        assertEquals(538, clock.behindIn(), "each counts once");
        for (int i = 0; i < 18; i++) clock.pestKilled();
        assertTrue(tick(1, 0), "the one that ends the wait is told too");
    }

    @Test
    void aQueueFoundFullHasNoKnownStart() {
        clock.learn(600, 5);
        clock.read(5, -1, true, now);
        assertEquals(-1, clock.behindIn());
        assertFalse(tick(900, 0));
        // The first count after a warp is no arrival.
        clock.arrived();
        clock.read(4, 20, false, now);
        clock.arrived();
        clock.read(5, 20, false, now);
        assertEquals(600, clock.interval());
    }
}
