package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SpecialPatternsTest {
    @Test
    void stripsBothGlyphsAndHealth() {
        var names = List.of("Zombie", "Zombie", "Sea Guardian", "Flaming Spider", "Zombie");
        var pattern = SpecialPatterns.CORRUPTED;
        for (int i = 0; i < names.size(); i++) {
            var m = pattern.compiled().matcher(pattern.examples().get(i));
            assertTrue(m.matches());
            assertEquals(names.get(i), m.group("name"));
            if (i == 0) {
                assertEquals("90", m.group("level"));
            }
        }
        // Feesh EntityUtils.kt captured tag, plus the trailing glyph groups its Jawbus tags carry.
        for (String line : List.of("[Lv1] ⚓☮ aCorrupted Squida 300/300❤", "[Lv1] ⚓☮ aCorrupted Squida 300/300❤ ✯✯")) {
            var m = pattern.compiled().matcher(line);
            assertTrue(m.matches(), line);
            assertEquals("Squid", m.group("name"));
            assertEquals("1", m.group("level"));
        }
        for (String line : List.of("[Lv90] Zombie 2,000/2,000❤", "Corrupted Fragment",
                "Totem of Corruption", "[Lv655] ☠ Voidgloom Seraph IV 94 Hits")) {
            assertFalse(pattern.compiled().matcher(line).matches());
        }
    }

    @Test
    void onlyRuneDrops() {
        var pattern = SpecialPatterns.RUNE_DROP.compiled();
        for (String name : List.of("Pestilence", "Bite", "Endersnake", "End")) {
            var m = pattern.matcher("VERY RARE DROP!  (◆ " + name + " Rune I)");
            assertTrue(m.matches());
            assertEquals(name, m.group("rune"));
            assertEquals("I", m.group("tier"));
        }
        assertTrue(pattern.matcher("RARE DROP! (2x Pestilence Rune III) (+1,234\uE01A Magic Find)").matches());
        assertTrue(pattern.matcher("VERY RARE DROP!  (◆ Bite Rune I) ").matches());
        for (String line : List.of("RARE! ◆ Ice Rune gift with [MVP+] Someone!", "RARE DROP! Enchanted Book",
                "VERY RARE DROP!  (Revenant Catalyst)")) {
            assertFalse(pattern.matcher(line).matches());
        }
    }
}
