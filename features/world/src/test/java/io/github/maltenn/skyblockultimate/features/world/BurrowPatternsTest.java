package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BurrowPatternsTest {
    @Test
    void resetAndOwnDeath() {
        assertTrue(BurrowPatterns.POOF.compiled().matcher("Poof! You have cleared your Griffin Burrows!").matches());
        assertFalse(BurrowPatterns.DEATH.compiled().matcher("☠ Someone was killed by Zombie.").matches());
    }

    @Test
    void doubledCountersWithFormattingGap() {
        for (String line : new String[]{"You finished the Griffin burrow chain! (8/8)",
                "You dug out a Griffin Burrow!  (4/8)", "You dug out a Griffin Burrow! (4/8)"}) {
            var match = BurrowPatterns.DUG.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(line.contains("finished") ? "8" : "4", match.group("index"));
            assertEquals("8", match.group("length"));
        }
    }

    @Test
    void stepsAreOptionalAndOtherMessagesIgnored() {
        for (var pattern : BurrowPatterns.ALL)
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        var pattern = BurrowPatterns.DUG.compiled();
        assertTrue(pattern.matcher("You dug out a Griffin Burrow! ").matches());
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
