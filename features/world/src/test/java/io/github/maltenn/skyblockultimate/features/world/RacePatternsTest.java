package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RacePatternsTest {
    @Test
    void onlyTheOperator() {
        var pattern = RacePatterns.LOCKED.compiled();
        String line = RacePatterns.LOCKED.examples().getFirst();
        assertTrue(pattern.matcher(line).matches());
        assertTrue(pattern.matcher(line + "   ").matches());
        assertFalse(pattern.matcher("[MVP+] Someone: " + line).find());
        assertFalse(pattern.matcher("[NPC] Lift Operator: Hello!").matches());
    }
}
