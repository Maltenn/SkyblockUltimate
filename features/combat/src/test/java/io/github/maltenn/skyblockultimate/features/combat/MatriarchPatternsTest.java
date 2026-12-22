package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MatriarchPatternsTest {
    @Test
    void wholeExamplesAndVariants() {
        for (var pattern : MatriarchPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            assertFalse(pattern.compiled().matcher("").matches());
        }
        var belly = MatriarchPatterns.BELLY.compiled();
        assertTrue(belly.matcher("  belly of the beast ").matches());
        assertFalse(belly.matcher("Belly of the Beast 2").matches());
        assertFalse(belly.matcher("Beast").matches());
        var lair = MatriarchPatterns.LAIR.compiled();
        assertTrue(lair.matcher(" Matriarch’s LAIR ").matches());
        assertFalse(lair.matcher("Matriarch").matches());
        assertFalse(lair.matcher("Matriarch's Lair Entrance").matches());
        var death = MatriarchPatterns.DEATH.compiled();
        assertTrue(death.matcher("☠ You burned to death.").matches());
        assertFalse(death.matcher(" ☠ ZeroHazel was killed by Ashfang.").matches());
        assertFalse(death.matcher("☠ You").matches());
        String line = "Your Matriarch Cubs attribute has granted you 2 additional Heavy Pearls! ";
        var cubs = MatriarchPatterns.CUBS.compiled();
        var match = cubs.matcher(line);
        assertTrue(match.matches());
        assertEquals("2", match.group("count"));
        assertFalse(cubs.matcher("[NPC] " + line).matches());
        assertFalse(cubs.matcher("Party > " + line).matches());
    }
}
