package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RiftClockTest {
    private final RiftClock clock = new RiftClock();

    @Test
    void normalDrainSkipsAndJumps() {
        clock.read(0, 500);
        assertEquals(0, clock.read(1000, 499));
        assertEquals(0, clock.read(4000, 496));
        assertEquals(1.0, clock.rate());
        assertEquals("draining", clock.state(4000));
        assertEquals(2, clock.read(5000, 497));
        assertEquals(-250, clock.read(6000, 246));
        assertEquals(1.0, clock.rate());
        assertEquals(500, clock.max());
        assertEquals("stale", clock.state(11000));
        assertTrue(clock.realSeconds(11000).isEmpty());
        assertEquals(0, clock.read(12000, 100));
    }

    @Test
    void halfDrainAndPause() {
        for (int i = 0; i <= 6; i++) clock.read(i * 1000L, 100 - i / 2);
        assertEquals("slow", clock.state(6000));
        assertEquals(0.5, clock.rate());
        assertEquals(194, clock.realSeconds(6000).orElseThrow());
        for (int i = 7; i <= 19; i++) clock.read(i * 1000L, 97);
        assertEquals(0, clock.rate());
        assertEquals("paused", clock.state(19000));
        assertTrue(clock.realSeconds(19000).isEmpty());
    }

    @Test
    void format() {
        assertEquals("0:05", RiftClock.format(5));
        assertEquals("7:32", RiftClock.format(452));
        assertEquals("1:21:59", RiftClock.format(4919));
    }
}
