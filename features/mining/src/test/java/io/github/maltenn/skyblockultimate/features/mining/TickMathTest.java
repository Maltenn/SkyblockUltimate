package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TickMathTest {
    @Test
    void exactSoftcaps() {
        for (int[] pair : new int[][]{{15,101}, {50,334}, {500,3334}, {600,4001}, {1500,10001}, {6000,40001}}) {
            assertEquals(pair[1], TickMath.speedFor(pair[0], 4));
            assertEquals(5, TickMath.ticks(pair[0], pair[1] - 1, 60));
            assertEquals(4, TickMath.ticks(pair[0], pair[1], 60));
        }
        assertEquals(4, TickMath.ticks(6000, 100000, 60));
    }

    @Test
    void instantAndUnknown() {
        for (int multiplier : new int[]{30, 60}) {
            int needed = multiplier == 60 ? 3001 : 1500;
            assertEquals(4, TickMath.ticks(50, needed - 1, multiplier));
            assertEquals(1, TickMath.ticks(50, needed, multiplier));
            assertTrue(TickMath.next(50, needed, multiplier).isEmpty());
        }
        for (int speed : new int[]{0, -1}) {
            assertEquals(0, TickMath.ticks(50, speed, 30));
            assertTrue(TickMath.next(50, speed, 30).isEmpty());
        }
    }

    @Test
    void nextGoal() {
        assertEquals(new TickMath.Goal(5, 3273, 273), TickMath.next(600, 3000, 60).orElseThrow());
        assertEquals(new TickMath.Goal(1, 36001, 32000), TickMath.next(600, 4001, 60).orElseThrow());
    }
}
