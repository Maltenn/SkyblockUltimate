package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PityLineTest {
    @Test
    void widgetAndLore() {
        assertEquals(new PityLine.Reading(640, 2000), PityLine.parse(" Glacite Mineshafts: 640/2,000").orElseThrow());
        assertEquals(1999, PityLine.parse("§eGlacite Mineshafts: §31,999/2,000").orElseThrow().current());
        assertEquals(3000, PityLine.parse("Glacite Mineshafts: 10/3,000").orElseThrow().max());
        assertTrue(PityLine.parse("Gemstones: 10/3,000").isEmpty());
        assertTrue(PityLine.parse("Glacite Mineshafts: 10/0").isEmpty());
    }
}
