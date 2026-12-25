package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LevelBarPatternsTest {
    @Test
    void examplesCaptureOnlyTheNumber() {
        for (var pattern : LevelBarPatterns.ALL) {
            boolean level = pattern == LevelBarPatterns.LEVEL;
            var expected = level ? List.of("287", "302", "399", "156", "399") : List.of("24", "45", "24");
            int index = 0;
            for (var example : pattern.examples()) {
                var match = pattern.compiled().matcher(example);
                assertTrue(match.matches(), example);
                assertEquals(expected.get(index++), match.group(level ? "level" : "xp"));
            }
            for (String text : List.of("SB Level: [302] 45/100 XP", "+5 SkyBlock XP (Fairy Souls) (45/100)",
                    "Progress to Level II: 50%", "100/100 XP", "Level 12345", "level 4", "Level 4]",
                    "Your SkyBlock Level: [287", "24/100 xp")) {
                assertFalse(pattern.compiled().matcher(text).find(), text);
            }
        }
        assertTrue(LevelBarPatterns.XP.compiled().matcher("━━━ 0/100 XP").matches());
    }
}
