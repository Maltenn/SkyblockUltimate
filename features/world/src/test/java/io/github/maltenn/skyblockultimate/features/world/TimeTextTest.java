package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TimeTextTest {
    @Test
    void rounding() {
        assertEquals("0.0s", TimeText.duration(0));
        assertEquals("10.0s", TimeText.duration(9950));
        assertEquals("1m 0s", TimeText.duration(59960));
        assertEquals("1m 1s", TimeText.duration(61000));
        assertEquals("1h 0m", TimeText.duration(3600000));
        assertEquals("1h 5m", TimeText.duration(3909000));
        assertEquals("faster by 1.8s", TimeText.faster(1800));
        assertEquals("under 0.4s", TimeText.time(390, true, true));
    }
}
