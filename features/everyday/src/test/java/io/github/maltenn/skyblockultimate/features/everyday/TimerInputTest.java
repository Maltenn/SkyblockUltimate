package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TimerInputTest {
    @ParameterizedTest
    @CsvSource({"90s, 90", "4m, 240", "1h30m, 5400", "1H, 3600", "4:00, 240", "1:02:03, 3723", "100:00, 6000", "24h, 86400"})
    void lengths(String text, long seconds) {
        assertEquals(seconds, TimerInput.seconds(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "4", "m", "4x", "4:0", "4:60", "a", "-5m", "5m3h"})
    void notALength(String text) {
        assertEquals(TimerInput.NONE, TimerInput.seconds(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0s", "25h", "24h1s"})
    void outOfRange(String text) {
        assertThrows(IllegalArgumentException.class, () -> TimerInput.seconds(text));
    }
}
