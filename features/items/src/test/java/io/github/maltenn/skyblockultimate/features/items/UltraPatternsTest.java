package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class UltraPatternsTest {
    @Test void examplesAndBoundaries() {
        for (var pattern : UltraPatterns.ALL) {
            for (var other : UltraPatterns.ALL) {
                for (var example : other.examples()) {
                    assertEquals(pattern == other, pattern.compiled().matcher(example).matches());
                }
            }
        }
        for (var bad : List.of("0", "01", "100", "1x", "Round: 1", "Timer: 3s", "")) {
            assertFalse(UltraPatterns.NUMBER.compiled().matcher(bad).matches());
        }
        assertTrue(UltraPatterns.NUMBER.compiled().matcher("99").matches());
        assertFalse(UltraPatterns.STAKES.compiled().matcher("Chronomatron ➜ Stakes").matches());
    }
}
