package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MobTypePatternsTest {
    @Test
    void referenceTags() {
        for (String icons : List.of("\uE084", "⚓♃", "\uE080\uE088\uE07B", "\uE07E\uE07B\uE077")) {
            var tag = MobTypePatterns.TAG;
            var match = tag.compiled().matcher(tag.examples().stream()
                    .filter(line -> line.contains(icons)).findFirst().orElseThrow());
            assertTrue(match.matches());
            assertEquals(icons, match.group("icons"));
            if (icons.startsWith("\uE07E")) {
                assertEquals("1250", match.group("level"));
                assertTrue(match.group("rest").startsWith("Empyrean King Minos"));
            }
        }
    }

    @Test
    void legacyGlyphsFromFeesh() {
        var tag = MobTypePatterns.TAG.compiled();
        var squid = tag.matcher("[Lv1] ⚓☮ Squid 100/100❤");
        assertTrue(squid.matches());
        assertEquals("⚓☮", squid.group("icons"));
        var jawbus = tag.matcher("[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯✯Ж");
        assertTrue(jawbus.matches());
        assertEquals("♆⚙♣", jawbus.group("icons"));
        assertTrue(jawbus.group("rest").startsWith("Lord Jawbus"));
        assertTrue(TypeTag.types("[Lv600] ♆⚙♣ Lord Jawbus 69M/100M❤").isEmpty());
    }

    @Test
    void ignoresOtherSymbols() {
        for (String text : List.of("[Lv90] Zombie 2,000/2,000❤", "[Lv655] ☠ Voidgloom Seraph IV 94 Hits",
                "✯ Zombie Commander 2M❤", "1,234,567", "\uE01A", "Spawned by: Player", "\uE090 Weather")) {
            assertFalse(MobTypePatterns.TAG.compiled().matcher(text).matches(), text);
        }
    }
}
