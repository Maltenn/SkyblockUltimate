package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TimerFormatTest {
    @Test
    void clock() {
        assertEquals("0:00.0", TimerFormat.clock(-2, true));
        assertEquals("0:00", TimerFormat.clock(0, false));
        assertEquals("0:07.3", TimerFormat.clock(7399, true));
        assertEquals("0:07", TimerFormat.clock(7399, false));
        assertEquals("12:05.0", TimerFormat.clock(725000, true));
        assertEquals("1:00:00", TimerFormat.clock(3600000, true));
        assertEquals("1:02:03", TimerFormat.clock(3723999, false));
        assertEquals("3s", TimerFormat.compact(3));
        assertEquals("1m 5s", TimerFormat.compact(65));
        assertEquals("1h", TimerFormat.compact(3600));
    }
}
