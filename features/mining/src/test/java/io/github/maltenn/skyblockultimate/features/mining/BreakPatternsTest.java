package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BreakPatternsTest {
    @Test
    void wholeLines() {
        for (var pattern : BreakPatterns.ALL) {
            for (var example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        for (String value : List.of("⸕1,234", "1234", "\ue002 1,234", "1234 ⸕")) {
            assertEquals(1234, SpeedReading.parse(List.of("Mining Speed: " + value)));
        }
        assertEquals(0, SpeedReading.parse(List.of("Mining Fortune: ☘120", "Gemstone Mining Speed: 1234",
                "[VIP] Alex: Mining Speed: 1234")));
        assertFalse(BreakPatterns.POWER.compiled().matcher("Alex: Breaking Power 9").matches());
    }
}
