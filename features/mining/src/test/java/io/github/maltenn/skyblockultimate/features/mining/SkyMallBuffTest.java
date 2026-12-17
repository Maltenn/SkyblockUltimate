package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.features.mining.SkyMallBuff.Kind;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SkyMallBuffTest {
    @Test
    void recognizesMiningWordingOnly() {
        assertEquals(Kind.SPEED, SkyMallBuff.classify("Gain +100 ⸕ Mining Speed."));
        assertEquals(Kind.FORTUNE, SkyMallBuff.classify("+50 ☘ Mining Fortune"));
        assertEquals(Kind.POWDER, SkyMallBuff.classify("Gain 15% more powder while mining."));
        assertEquals(Kind.COOLDOWN, SkyMallBuff.classify("Mining Speed Boost cooldown reduced."));
        assertEquals(Kind.GOBLINS, SkyMallBuff.classify("10x chance for Golden or Diamond Goblins."));
        assertEquals(Kind.TITANIUM, SkyMallBuff.classify("5x TITANIUM drops"));
        assertEquals(Kind.UNKNOWN, SkyMallBuff.classify("Gain +20 Helix Fortune."));
        assertEquals(Kind.UNKNOWN, SkyMallBuff.classify("Fortune"));
        assertEquals(Kind.UNKNOWN, SkyMallBuff.classify("Speed"));
    }

    @Test
    void tidiesAndLimitsCardText() {
        assertEquals("+123 ⸕ Mining Speed", SkyMallBuff.label("  Gain   +123 ⸕ Mining   Speed. "));
        assertEquals("a".repeat(32), SkyMallBuff.label("a".repeat(32)));
        assertEquals("a".repeat(31) + "…", SkyMallBuff.label("a".repeat(33)));
    }

    @Test
    void ignoresJunkAndDuplicates() {
        assertEquals(Set.of(Kind.GOBLINS, Kind.POWDER),
                SkyMallBuff.parseList(" Goblins, junk,,POWDER goblins  "));
        assertEquals(Set.of(), SkyMallBuff.parseList(null));
    }
}
