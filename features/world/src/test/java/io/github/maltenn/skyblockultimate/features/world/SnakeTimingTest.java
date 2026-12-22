package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class SnakeTimingTest {
    @Test
    void adaptsAfterFourGapsWithoutCountingPausesAsSpeed() {
        var s = new SnakeChain(new Vec3(0, 0, 0), "stone", 0);
        for (int i = 1; i <= 4; i++) {
            assertEquals(250, s.threshold);
            s.move(new Vec3(i, 0, 0), "stone", i * 160);
        }
        assertEquals(400, s.threshold);
        assertFalse(s.settle(1040));
        assertTrue(s.settle(1041));
        assertEquals(1000, s.move(new Vec3(5, 0, 0), "stone", 2040));
        assertEquals(400, s.threshold);
    }

    @Test
    void medianNeedsThreeValidSamplesAndForgetsOldCalms() {
        var t = new SnakeTiming();
        for (long n : new long[]{299, 30001, 300, 30000}) t.record(n);
        assertEquals(2, t.count());
        assertEquals(0, t.median());
        t.record(1800);
        assertEquals(1800, t.median());
        assertEquals(600, t.remaining(1200));
        assertEquals(0, t.remaining(1900));
        t.record(1200);
        assertEquals(1500, t.median());
        for (int i = 0; i < 14; i++) t.record(400);
        assertEquals(12, t.count());
        assertEquals(400, t.median());
    }
}
