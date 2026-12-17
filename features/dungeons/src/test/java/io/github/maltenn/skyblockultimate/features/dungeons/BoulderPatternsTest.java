package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoulderPatternsTest {
    @Test
    void onlyBoulder() {
        var pattern = BoulderPatterns.PUZZLE;
        for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        for (String other : new String[]{"Ice Fill", "Boulders", "Simon Says"}) {
            assertFalse(pattern.compiled().matcher(other).matches());
        }
    }
}
