package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AnvilPatternsTest {
    @Test
    void levels() {
        var examples = AnvilPatterns.EXP_LEVELS.examples();
        long[] expected = {0, 10, 350, 140};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], AnvilSlots.levels(List.of(examples.get(i)), false).orElseThrow());
        }
        assertEquals(1200, AnvilSlots.levels(List.of(" 1,200 Exp Levels "), false).orElseThrow());
        for (String line : List.of("Exp Levels", "Cost: 10 coins", "140 Levels", "Apply Cost: 140 Exp Levels!")) {
            assertTrue(AnvilSlots.levels(List.of(line), false).isEmpty());
        }
    }
}
