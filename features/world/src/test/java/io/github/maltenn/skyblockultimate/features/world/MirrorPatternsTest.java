package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;

class MirrorPatternsTest {
    @Test void distinctFailLines() {
        for (var pattern : MirrorPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                assertTrue(pattern.compiled().matcher(" " + example.substring(0, example.length() - 1).replace(" ", "  ") + " ").matches());
                for (var other : MirrorPatterns.ALL)
                    if (other != pattern) assertFalse(other.compiled().matcher(example).matches());
            }
        }
        assertTrue(DancePatterns.AREA.compiled().matcher("Mirrorverse").matches());
    }
}
