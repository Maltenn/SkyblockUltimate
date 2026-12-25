package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ButtonPatternsTest {
    @Test
    void examplesOnly() {
        for (var pattern : ButtonPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                assertFalse(pattern.compiled().matcher("Party > Me: " + example).matches());
            }
        }
        var hit = ButtonPatterns.HIT.compiled().matcher("You have hit 10/56 of the wooden buttons!");
        assertTrue(hit.matches());
        assertEquals("10", hit.group("hit"));
        assertEquals("56", hit.group("total"));
    }
}
