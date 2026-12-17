package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MythTagTest {
    @Test
    void amountsAndIcons() {
        var king = MythTag.parse("[Lv280] ✿ King Minos 1.5M/1B❤ ★").orElseThrow();
        assertEquals(new MythTag.Parsed("King Minos", 280, 1_500_000, 1_000_000_000, -1, true, true), king);
        var hunter = MythTag.parse("Minos Hunter 2,000/250k❤").orElseThrow();
        assertEquals(2000, hunter.health());
        assertEquals(250000, hunter.max());
        var rare = MythTag.parse("★ Manticore 20M❤").orElseThrow();
        assertTrue(rare.shuriken());
        assertEquals(-1, rare.max());
        assertEquals(20000000, rare.health());
        assertEquals(50, MythTag.parse("50 Hits").orElseThrow().hits());
    }

    @Test
    void packIconsAndLegacyShuriken() {
        var king = MythTag.parse("[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M❤ \uE01A").orElseThrow();
        assertEquals(new MythTag.Parsed("Empyrean King Minos", 1250, 100000000, 100000000, -1, true, true), king);
        assertTrue(MythTag.parse("✿ Sphinx 0/20M❤ ✯").orElseThrow().shuriken());
    }

    @Test
    void malformed() {
        assertTrue(MythTag.parse(null).isEmpty());
        for (String text : List.of("", "?", "[Lv3] 123", "Sphinx 2,3❤", "1".repeat(80) + " Hits",
                "King Minos 99999999999999999B❤", "a".repeat(1000)))
            assertTrue(MythTag.parse(text).isEmpty(), text);
    }
}
