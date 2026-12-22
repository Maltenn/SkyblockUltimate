package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FreshTimersTest {
    private final FreshTimers timers = new FreshTimers();

    @Test
    void echoesDoNotExtendTimers() {
        assertTrue(timers.own(10, 0));
        assertFalse(timers.start("Me", true, 10, 2000));
        assertEquals("You 8s", FreshTimers.label(timers.active(2000)));
        assertTrue(timers.start("Me", true, 10, 2001));
        assertEquals("You 10s", FreshTimers.label(timers.active(2001)));
        assertEquals("You 1s", FreshTimers.label(timers.active(12000)));
        assertTrue(timers.active(12001).isEmpty());
    }

    @Test
    void serverDurationCorrectsAnEstimateAndLastsOneRun() {
        assertEquals(12, timers.partyDuration(12));
        timers.start("Me", true, 12, 0);
        assertFalse(timers.own(5, 1000));
        assertEquals("You 4s", FreshTimers.label(timers.active(1000)));
        assertEquals(5, timers.partyDuration(12));
        timers.clear();
        assertEquals(12, timers.partyDuration(12));
    }

    @Test
    void selfThenSoonestThreeWithOverflow() {
        timers.start("Alex", false, 4, 0);
        assertFalse(timers.start("alex", false, 10, 500));
        timers.own(10, 500);
        timers.start("Sam", false, 3, 500);
        timers.start("B", false, 8, 500);
        timers.start("C", false, 9, 500);
        assertEquals("You 10s · Sam 3s · Alex 4s · +2", FreshTimers.label(timers.active(500)));
    }
}
