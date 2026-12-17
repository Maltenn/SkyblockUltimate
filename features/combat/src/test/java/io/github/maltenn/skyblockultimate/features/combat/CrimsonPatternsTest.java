package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonBoss.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class CrimsonPatternsTest {
    private String name(TextPattern pattern, String line) {
        var match = pattern.compiled().matcher(line);
        assertTrue(match.matches(), line);
        return match.group("name");
    }

    @Test
    void announcements() {
        for (var pattern : CrimsonPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(byName(name(pattern, example)).isPresent());
        }
        assertEquals("MAGE OUTLAW", name(CrimsonPatterns.DOWN, "                 MAGE OUTLAW DOWN! "));
        assertEquals("BARBARIAN DUKE X", name(CrimsonPatterns.DOWN, "BARBARIAN DUKE X DOWN!"));
        assertEquals("Mage Outlaw", name(CrimsonPatterns.SPAWNING, "BEWARE - Mage Outlaw Is Spawning."));
        assertEquals(BLADESOUL, byName(" BlaDeSoul ").orElseThrow());
    }

    @Test
    void unrelatedLines() {
        for (var pattern : CrimsonPatterns.ALL) {
            assertFalse(pattern.compiled().matcher("[MVP+] Alex: BLADESOUL DOWN!").matches());
            assertFalse(pattern.compiled().matcher("Party > Alex: BEWARE - Bladesoul Is Spawning.").matches());
        }
        assertTrue(byName(name(CrimsonPatterns.DOWN, "DRAGON DOWN!")).isEmpty());
    }
}
