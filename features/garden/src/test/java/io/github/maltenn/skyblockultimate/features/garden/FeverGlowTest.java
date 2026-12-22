package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FeverGlowTest {
    @Test void lastTenSecondsRoundToWholePercent() {
        assertEquals(25, FeverGlow.percent(60, 25));
        assertEquals(25, FeverGlow.percent(10, 25));
        assertEquals(15, FeverGlow.percent(6, 25));
        assertEquals(13, FeverGlow.percent(5, 25));
        assertEquals(3, FeverGlow.percent(1, 25));
        assertEquals(0, FeverGlow.percent(0, 25));
        assertEquals(0, FeverGlow.percent(Long.MIN_VALUE, 60));
        assertEquals(1, FeverGlow.percent(1, 5));
        assertEquals(30, FeverGlow.percent(5, 60));
        assertEquals(60, FeverGlow.percent(Long.MAX_VALUE, 60));
    }
}
