package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CoordSharePatternsTest {
    @Test
    void exactRefusalOnly() {
        var pattern = CoordSharePatterns.REFUSED.compiled();
        String text = "You cannot say the same message twice";
        assertTrue(pattern.matcher(text + "!").matches());
        assertFalse(pattern.matcher(text).matches());
        assertFalse(pattern.matcher("Party > Bob: " + text + "!").matches());
        assertFalse(pattern.matcher("").matches());
    }
}
