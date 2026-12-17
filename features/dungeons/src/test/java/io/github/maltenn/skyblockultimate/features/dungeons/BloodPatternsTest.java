package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BloodPatternsTest {
    @Test
    void lines() {
        for (var pattern : BloodPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        String boss = "[BOSS] The Watcher: ";
        String move = "Let's see how you can handle this.";
        for (String line : new String[]{"You'll do.", "This guy looks like a fighter.", move, "Go, fight!",
                "Hmmm... This one!", "Go and live again!"}) {
            var m = BloodPatterns.SUMMON.compiled().matcher(boss + line);
            assertTrue(m.matches());
            assertEquals(line, m.group("line"));
            assertEquals(line.equals(move), BloodPatterns.MOVE.compiled().matcher(boss + line).matches());
        }
        for (String other : new String[]{boss + "Ah, we meet again...", boss + "That will be enough for now.",
                boss + "You have proven yourself. You may pass.", "Player1: " + move, "[BOSS] Bonzo: " + move}) {
            assertFalse(BloodPatterns.SUMMON.compiled().matcher(other).find());
            assertFalse(BloodPatterns.MOVE.compiled().matcher(other).find());
        }
        assertFalse(BloodPatterns.WATCHER.compiled().matcher("Watcher Fan").matches());
    }
}
