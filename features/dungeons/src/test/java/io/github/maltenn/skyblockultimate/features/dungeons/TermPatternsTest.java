package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TermPatternsTest {
    @Test
    void melodyOnly() {
        var title = TermPatterns.MELODY.compiled();
        assertTrue(title.matcher("Click the button on time!").matches());
        assertTrue(title.matcher("Click the button on time").matches());
        assertTrue(title.matcher("Click the button on time!  ").matches());
        for (String other : TermKindTest.TITLES.subList(0, 5)) assertFalse(title.matcher(other).matches());
    }
}
