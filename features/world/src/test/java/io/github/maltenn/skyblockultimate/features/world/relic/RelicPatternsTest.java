package io.github.maltenn.skyblockultimate.features.world.relic;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class RelicPatternsTest {
    private static boolean matches(TextPattern pattern, String line) { return pattern.compiled().matcher(line).matches(); }

    @Test
    void examplesAndVariants() {
        for (TextPattern pattern : RelicPatterns.ALL)
            for (String example : pattern.examples()) assertTrue(matches(pattern, example), example);
        var line = RelicPatterns.FOUND.compiled().matcher("+5,000 Coins! (3/28 Relics) ");
        assertTrue(line.matches());
        assertEquals("3", line.group("found"));
        assertEquals("28", line.group("total"));
        assertTrue(matches(RelicPatterns.ALREADY, "You’ve already found this relic!"));
        assertTrue(matches(RelicPatterns.ALL_FOUND, " You’ve already found all the relics!"));
    }

    @Test
    void otherLines() {
        for (String line : List.of("+10,000 Coins!", "Party > Alice: +10,000 Coins! (2/28 Relics)",
                "You've already found this Fairy Soul!", "You found a Minos Relic!"))
            for (TextPattern pattern : RelicPatterns.ALL) assertFalse(matches(pattern, line), line);
    }
}
