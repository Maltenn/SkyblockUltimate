package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
class SimonPatternsTest {
    @Test
    void progressOnly() {
        var pattern = SimonPatterns.PROGRESS;
        for (String example : pattern.examples()) {
            var match = pattern.compiled().matcher(example);
            assertTrue(match.matches());
            assertEquals(example, match.group("name") + " " + match.group("kind") + "! ("
                    + match.group("done") + "/" + match.group("total") + ")");
        }
        for (String prefix : new String[]{"Player1: ", "[BOSS] "}) {
            assertFalse(pattern.compiled().matcher(prefix + "Bob completed a device! (1/7)").matches());
        }
    }
}
