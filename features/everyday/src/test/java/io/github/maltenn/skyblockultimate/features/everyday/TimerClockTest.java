package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.TimerClock.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimerClockTest {
    private final TimerClock clock = new TimerClock();

    @Test
    void stopwatch() {
        assertTrue(clock.finish(0).isEmpty());
        clock.start(100);
        clock.start(200);
        assertEquals(0, clock.elapsed(50));
        clock.pause(300);
        assertEquals(200, clock.elapsed(500));
        clock.start(700);
        assertEquals(450, clock.finish(950).orElseThrow());
        assertEquals(State.DONE, clock.state());
        assertTrue(clock.finish(960).isEmpty());
        clock.start(1000);
        clock.restart(1050);
        clock.pause(1100);
        assertEquals(50, clock.finish(1500).orElseThrow());
        assertEquals(3, clock.runs());
    }

    @Test
    void pauseWarningAndZero() {
        clock.configure(Mode.COUNTDOWN, 1000, 300, false);
        clock.start(0);
        clock.pause(500);
        assertTrue(clock.advance(2000).isEmpty());
        assertEquals(.5f, clock.progress(2000));
        clock.start(2000);
        assertEquals(List.of(Edge.WARNING), clock.advance(2200));
        assertTrue(clock.advance(2300).isEmpty());
        assertEquals(List.of(Edge.ZERO), clock.advance(2600));
        assertEquals(State.DONE, clock.state());
        assertEquals(0, clock.left(3000));
        assertTrue(clock.advance(3100).isEmpty());
        clock.start(4000);
        assertEquals(List.of(Edge.WARNING, Edge.ZERO), clock.advance(5000));
        assertTrue(clock.finish(5100).isEmpty());
        assertEquals(State.IDLE, clock.state());
    }

    @Test
    void repeatRetainsPhaseAndCapsCatchUp() {
        clock.configure(Mode.COUNTDOWN, 1000, 0, true);
        clock.start(200);
        assertEquals(List.of(Edge.ZERO, Edge.ZERO, Edge.ZERO), clock.advance(3300));
        assertEquals(900, clock.left(3300));
        assertEquals(10, clock.advance(20500).size());
        assertEquals(21, clock.runs());
        assertEquals(700, clock.left(20500));
        assertEquals(List.of(Edge.ZERO), clock.advance(21200));
    }

    @Test
    void configuration() {
        clock.configure(Mode.COUNTDOWN, 500, 0, true);
        clock.start(0);
        clock.configure(Mode.COUNTDOWN, 1000, 0, true);
        assertEquals(400, clock.left(100));
        assertEquals(List.of(Edge.ZERO), clock.advance(600));
        assertEquals(900, clock.left(600));
        clock.configure(Mode.STOPWATCH, 500, 0, false);
        assertEquals(State.IDLE, clock.state());
        assertEquals(0, clock.elapsed(800));
    }
}
