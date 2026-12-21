package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class DamageSplashTest {
    @Test
    void compactAndAsymmetricSources() {
        assertEquals(12500, DamageSplash.parse("12.5k").orElseThrow().amount());
        assertEquals(12000, DamageSplash.parse("12K✷ﬗ+").orElseThrow().amount());
        assertEquals(1000000, DamageSplash.parse("✧1M✯").orElseThrow().amount());
        assertEquals(1000000000, DamageSplash.parse("1B✧").orElseThrow().amount());
    }

    @Test
    void referenceSplashes() {
        assertEquals(86761, DamageSplash.parse("86761").orElseThrow().amount());
        var crit = DamageSplash.parse("✧3470472✧").orElseThrow();
        assertTrue(crit.crit());
        assertEquals(3470472, crit.amount());
        assertEquals(179_481_824_995L, DamageSplash.parse("179,481,824,995").orElseThrow().amount());
        assertEquals("☄", DamageSplash.parse("✧4,949✧☄").orElseThrow().suffix());
    }

    @Test
    void strictFramesAndSources() {
        assertEquals(12345, DamageSplash.parse("12,345").orElseThrow().amount());
        assertFalse(DamageSplash.parse("987").orElseThrow().crit());
        for (String frame : List.of("✧", "✯")) {
            for (String suffix : List.of("", "❤", "⚔", "☄", "♞", "+")) {
                var hit = DamageSplash.parse(frame + "1,234,567" + frame + suffix).orElseThrow();
                assertTrue(hit.crit());
                assertEquals(frame, hit.frame());
                assertEquals(suffix, hit.suffix());
                assertEquals(1234567, hit.amount());
            }
        }
        for (String text : List.of("[Lv90] Zombie 2,000/2,000❤", "1/5", "45%", "999999999999B", "3s",
                "Spawned by: Alex", "1,23", "1.2.3k", "9223372036854775808")) {
            assertTrue(DamageSplash.parse(text).isEmpty(), text);
        }
    }
}
