package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BurrowPatternsTest {
    @Test
    void stepsAreOptionalAndOtherMessagesIgnored() {
        for (var pattern : BurrowPatterns.ALL)
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        var pattern = BurrowPatterns.DUG.compiled();
        var match = pattern.matcher("You dug out a Griffin Burrow! (2/4)");
        assertTrue(match.matches());
        assertEquals("2", match.group("index"));
        assertEquals("4", match.group("length"));
        match = pattern.matcher("You finished the Griffin Burrow chain!");
        assertTrue(match.matches());
        assertNull(match.group("index"));
        assertNull(match.group("length"));
        assertFalse(pattern.matcher("You summoned your Griffin!").matches());
        assertFalse(pattern.matcher("You dug out a Minos Hunter!").matches());
        assertFalse(pattern.matcher("[Sacks] +1 Griffin Feather").matches());
    }
}
