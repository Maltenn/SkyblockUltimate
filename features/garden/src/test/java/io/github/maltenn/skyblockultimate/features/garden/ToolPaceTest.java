package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ToolPaceTest {
    private final ToolPace pace = new ToolPace();

    private long farm(long from, int seconds, double each) {
        long now = from;
        for (int i = 0; i <= seconds * 4; i++) {
            now = from + i * 250L;
            pace.gain(each, now);
        }
        return now;
    }

    @Test void nothingBeforeTwentySeconds() {
        assertTrue(pace.perSecond(0).isEmpty());
        long now = farm(1_000, 19, 10);
        assertTrue(pace.perSecond(now).isEmpty());
        pace.gain(40, now + 1_000);
        assertEquals(40, pace.perSecond(now + 1_000).orElseThrow(), 1e-9);
    }

    @Test void followsTheLastMinute() {
        long now = farm(1_000, 120, 10);
        assertEquals(40, pace.perSecond(now).orElseThrow(), 1e-9);
        now = farm(now + 250, 70, 20);
        assertEquals(80, pace.perSecond(now).orElseThrow(), 1e-9);
    }

    @Test void nothingAfterAPauseUntilMeasuredAgain() {
        long now = farm(1_000, 30, 10);
        assertTrue(pace.perSecond(now + ToolPace.PAUSE).isPresent());
        assertTrue(pace.perSecond(now + ToolPace.PAUSE + 1).isEmpty());
        now = farm(now + 60_000, 10, 10);
        assertTrue(pace.perSecond(now).isEmpty());
        now = farm(now + 250, 10, 10);
        assertEquals(40, pace.perSecond(now).orElseThrow(), 1e-9);
    }

    @Test void resetAndAClockSetBack() {
        long now = farm(100_000, 30, 10);
        assertTrue(pace.perSecond(now - 1_000).isEmpty());
        pace.reset();
        assertTrue(pace.perSecond(now).isEmpty());
    }
}
