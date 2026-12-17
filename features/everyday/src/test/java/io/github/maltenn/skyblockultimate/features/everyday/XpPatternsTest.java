package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class XpPatternsTest {
    @Test
    void tabRequiresSkyblockFraction() {
        for (var pattern : XpPatterns.ALL) {
            for (var example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var pattern = XpPatterns.TAB_PROGRESS.compiled();
        assertFalse(pattern.matcher("SB Level: [12]").matches());
        assertFalse(pattern.matcher("Mining: [12] 45/100 XP").matches());
    }
}
