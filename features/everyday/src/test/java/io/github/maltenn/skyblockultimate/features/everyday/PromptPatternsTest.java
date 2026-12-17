package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PromptPatternsTest {
    @Test
    void examplesAndNoise() {
        for (var pattern : PromptPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
            for (String noise : List.of("[NPC] Trevor: Ready?", "Party > Alex: [YES]", "Guild > Alex: [Trade]",
                    "[Sacks] +25 items", "[MVP+] Steve joined", "[Click here]", "Steve! [Answer]")) {
                assertFalse(pattern.compiled().matcher(noise).matches(), noise);
            }
        }
    }
}
