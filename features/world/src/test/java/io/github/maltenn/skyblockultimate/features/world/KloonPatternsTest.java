package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KloonPatternsTest {
    @Test
    void wholeMessagesAndTitles() {
        for (var pattern : KloonPatterns.ALL)
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        assertFalse(KloonPatterns.HACKING.compiled().matcher("Hacking Menu").matches());
        assertFalse(KloonPatterns.PICKER.compiled().matcher("Hacked Terminal").matches());
        String prefix = "You've set the color of this terminal to ";
        var pattern = KloonPatterns.SET.compiled();
        for (var color : KloonColor.values()) {
            var match = pattern.matcher(prefix + color + "!");
            assertTrue(match.matches());
            assertEquals(color, KloonColor.parse(match.group("color")));
        }
        assertFalse(pattern.matcher("Party > Alice: " + prefix + "RED!").matches());
        assertFalse(pattern.matcher(prefix + "!").matches());
        assertFalse(pattern.matcher(prefix + "Red!").matches());
        assertNull(KloonColor.parse("LIGHT_BLUE"));
    }

    @Test
    void guessesRequireWholeWords() {
        var pattern = KloonPatterns.COLOR.compiled();
        assertTrue(pattern.matcher("Pick rEd!").matches());
        assertFalse(pattern.matcher("Credits").matches());
        assertFalse(pattern.matcher("Redstone").matches());
    }
}
