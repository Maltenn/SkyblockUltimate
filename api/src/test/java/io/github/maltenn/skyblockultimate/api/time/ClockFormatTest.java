package io.github.maltenn.skyblockultimate.api.time;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ClockFormatTest {
    @Test
    void bothWays() {
        var evening = LocalDateTime.of(2026, 12, 5, 17, 4, 9);
        assertEquals("17:04", ClockFormat.of("HH:mm", "24h").format(evening));
        assertEquals("5:04 PM", ClockFormat.of("HH:mm", "12h").format(evening));
        assertEquals("5 Dec 2026, 5:04:09 PM", ClockFormat.of("d MMM yyyy, HH:mm:ss", "12h").format(evening));
        assertEquals("5:04 PM Sat", ClockFormat.of("HH:mm EEE", "12h").format(evening));
        assertEquals("0:00 12 AM 11 AM 12 PM 11 PM", String.join(" ", ClockFormat.hour(0, "24h"), ClockFormat.hour(0, "12h"),
                ClockFormat.hour(11, "12h"), ClockFormat.hour(12, "12h"), ClockFormat.hour(23, "12h")));
    }
}
