package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ZoomMotionTest {
    @Test
    void symmetricContinuousMotion() {
        double in = 1;
        double out = 8;
        for (int i = 0; i < 30; i++) {
            double next = ZoomMotion.follow(in, 8, 10_000_000, 180);
            assertTrue(next > in && next < 8);
            in = next;
            out = ZoomMotion.follow(out, 1, 10_000_000, 180);
            assertEquals(8, in * out, 1e-10);
        }
        assertEquals(in, ZoomMotion.follow(in, 2, 0, 180), 1e-10);
        double next = ZoomMotion.follow(in, 2, 10_000_000, 180);
        assertTrue(next < in && next > 2);
        assertEquals(4, ZoomMotion.follow(1, 4, 0, 0));
        assertEquals(4, ZoomMotion.follow(1, 4, 250_000_001, 180));
        assertEquals(4, ZoomMotion.follow(Double.NaN, 4, 1, 180));
        assertEquals(4, ZoomMotion.follow(3.999, 4, 1, 180));
        assertEquals(1, ZoomMotion.follow(1, Double.NaN, 1, 180));
    }

    @Test
    void wheelAndViewLimits() {
        assertEquals(32, ZoomMotion.stepped(31, 2, 1));
        assertEquals(1.25, ZoomMotion.stepped(2, 2, -1));
        assertEquals(5, ZoomMotion.stepped(4, 1.25, 20));
        assertEquals(1, ZoomMotion.fov(10, 32));
        assertEquals(70, ZoomMotion.fov(70, 1));
        assertEquals(1, ZoomMotion.sensitivity("vanilla", 4));
    }
}
