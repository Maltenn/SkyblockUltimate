package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ReforgePatternsTest {
    @Test void examples() {
        assertEquals(8, ReforgePatterns.ALL.size());
        for (var pattern : ReforgePatterns.ALL)
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        var rolled = ReforgePatterns.ROLLED.compiled();
        var match = rolled.matcher(ReforgePatterns.ROLLED.examples().getFirst());
        assertTrue(match.matches());
        assertEquals("Gentle Dreadlord Sword", match.group("from"));
        assertEquals("Heroic Dreadlord Sword", match.group("to"));
        assertTrue(rolled.matcher("You reforged your Sword into an Epic Sword!").matches());
        assertFalse(rolled.matcher(ReforgePatterns.APPLIED.examples().getFirst()).matches());
        assertTrue(ReforgePatterns.APPLIED.compiled().matcher("You applied an Orb to your Sword!").matches());
        for (String wait : ReforgePatterns.WAIT.examples()) assertFalse(rolled.matcher(wait).matches());
    }
}
