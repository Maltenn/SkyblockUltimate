package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class WaterPatternsTest {
    @Test void namesOnly() {
        for (var key : WaterPatterns.ALL) {
            for (var example : key.examples()) assertTrue(key.compiled().matcher(example).matches());
            assertFalse(key.compiled().matcher("Ice Fill").matches());
            assertFalse(key.compiled().matcher("Water Board: [✦]").matches());
        }
    }
}
