package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class KuudraBuildPatternsTest {
    @Test
    void onlyTheIntendedPatternMatches() {
        var patterns = List.of(KuudraBuildPatterns.TOTAL, KuudraBuildPatterns.PILE, KuudraBuildPatterns.DONE);
        for (var pattern : patterns) {
            for (var other : patterns) {
                for (String example : other.examples()) {
                    assertEquals(pattern == other, pattern.compiled().matcher(example).matches(), example);
                }
            }
            for (String text : List.of("Supply chest here", "Supply received", "✓ SUPPLIES RECEIVED ✓",
                    "SNEAK + PUNCH", "Sneak and punch to build!",
                    "45", "[Lv90] Zombie 2,000/2,000❤", "Dropship", "Progress 101%", "Build 101%", "Ballista 2.5%")) {
                assertFalse(pattern.compiled().matcher(text).matches(), text);
            }
        }
    }
}
