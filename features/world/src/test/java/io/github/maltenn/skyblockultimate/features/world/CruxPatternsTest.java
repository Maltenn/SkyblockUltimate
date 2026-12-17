package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CruxPatternsTest {
    @Test
    void plainLines() {
        for (var pattern : CruxPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String junk : List.of("+3 Rift Damage", "Scribe Crux", ""))
                assertFalse(pattern.compiled().matcher(junk).matches());
        }
        for (String tier : List.of("3", "VIII", "-", "X")) {
            var m = CruxPatterns.PROGRESS.compiled().matcher(tier + " Wild Scribe : 1,010 / 2,500 kills");
            assertTrue(m.matches());
            assertEquals(tier, m.group("tier"));
            assertEquals("Wild Scribe", m.group("kind"));
            assertEquals("1,010", m.group("current"));
            assertEquals("2,500", m.group("needed"));
        }
        assertTrue(CruxPatterns.MAXED.compiled().matcher("VII Volt: mAxEd!").matches());
        assertTrue(CruxPatterns.BONUS_HEADING.compiled().matcher("Total bonuses :").matches());
    }
}
