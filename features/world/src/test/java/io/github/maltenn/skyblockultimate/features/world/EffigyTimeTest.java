package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class EffigyTimeTest {
    @Test
    void countdowns() {
        assertEquals(899000, EffigyTime.parse("14m59s").orElseThrow());
        assertEquals(65000, EffigyTime.parse("1m 5s").orElseThrow());
        assertEquals(45000, EffigyTime.parse("45s").orElseThrow());
        assertEquals(0, EffigyTime.parse("0s").orElseThrow());
        assertTrue(EffigyTime.parse("junk").isEmpty());
        assertTrue(EffigyTime.parse("1m 67s").isEmpty());
    }
}
