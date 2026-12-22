package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShyPatternsTest {
    @Test
    void wholeLines() {
        for (var pattern : ShyPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String text : List.of("Look away from the light", "Eek! Eek!", "[Lv5] Shy",
                    "Don't look at me please", "Shy Crux", "Shyguy", ""))
                assertFalse(pattern.compiled().matcher(text).matches(), text);
        }
        assertTrue(ShyPatterns.SHY.compiled().matcher("SHY").matches());
        assertFalse(ShyPatterns.CUE.compiled().matcher("Shy").matches());
        for (String text : List.of("I’m ugly! :(", "Don’t look at me!", "  Look away!  ", "LOOK AWAY!",
                "I'm ugly!", "Look away", "I'm ugly :(", "Eek", "Don't look at me"))
            assertTrue(ShyPatterns.CUE.compiled().matcher(text).matches(), text);
    }
}
