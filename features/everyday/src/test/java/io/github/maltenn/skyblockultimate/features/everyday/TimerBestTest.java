package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TimerBestTest {
    @Test
    void labels() {
        assertEquals("lap_2", TimerBest.key(" Lap ! / 2 "));
        assertEquals("c", TimerBest.key(" ", "c"));
        assertEquals(40, TimerBest.key("ab".repeat(40)).length());
        assertEquals(123, TimerBest.decode(TimerBest.encode(123)).orElseThrow());
        for (String bad : new String[]{"", "abc", "-1", "0", "3.5", "9".repeat(30)}) {
            assertTrue(TimerBest.decode(bad).isEmpty());
        }
    }

    @Test
    void records() {
        assertTrue(TimerBest.better("fastest", 10, -1));
        assertFalse(TimerBest.better("fastest", 9, 50));
        assertTrue(TimerBest.better("fastest", 20, 25));
        assertFalse(TimerBest.better("fastest", 25, 25));
        assertTrue(TimerBest.better("longest", 26, 25));
        assertFalse(TimerBest.better("longest", 20, 25));
        assertFalse(TimerBest.better("off", 20, -1));
    }
}
