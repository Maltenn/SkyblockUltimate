package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AntPatternsTest {
    @Test
    void onlyTheWholeAnnouncement() {
        var pattern = AntPatterns.ANTHILL.compiled();
        String line = "You destroyed an anthill, angering the ants inside!";
        assertTrue(pattern.matcher(line).matches());
        assertFalse(pattern.matcher("[MVP+] Someone: " + line).matches());
        assertFalse(pattern.matcher(line.substring(0, line.length() - 1)).matches());
    }

    @Test
    void onlyTheMobName() {
        var pattern = AntPatterns.QUEEN.compiled();
        assertTrue(pattern.matcher("Queen Ant").matches());
        assertFalse(pattern.matcher("Queen Ant Shard").matches());
        assertFalse(pattern.matcher("Queen Bee").matches());
        assertFalse(pattern.matcher("Ant").matches());
    }
}
