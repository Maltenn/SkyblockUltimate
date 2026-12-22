package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BarnPatternsTest {
    @Test
    void wholeNpcLinesOnly() {
        for (var pattern : BarnPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example + "  ").matches());
                assertFalse(pattern.compiled().matcher("[MVP+] Someone: " + example).matches());
            }
            assertFalse(pattern.compiled().matcher("[NPC] Treasure Hunters: I saw some treasure by a cow skull near the village.").matches());
            assertFalse(pattern.compiled().matcher("[NPC] Friendly Hiker: The food I want is from a cow.").matches());
        }
    }

    @Test
    void allHints() {
        for (String text : TreasureHints.BUNDLED.hints().keySet()) {
            String line = "[NPC] Treasure Hunter: " + text;
            var match = BarnPatterns.HINT.compiled().matcher(line + "   ");
            assertTrue(match.matches());
            assertEquals(text, match.group("hint"));
            for (var pattern : ChatCoordPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches());
        }
    }

    @Test
    void bothOpeningsForEveryFood() {
        for (var food : HikerFood.values()) {
            for (String kind : List.of("The food I want is", "I asked for food that is")) {
                var match = BarnPatterns.WANT.compiled().matcher("[NPC] Hungry Hiker: ✆ " + kind + " " + food.description + " ");
                assertTrue(match.matches());
                assertEquals(kind, match.group("kind"));
                assertEquals(food.description, match.group("food"));
            }
        }
    }
}
