package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
class VerminPatternsTest {
    @Test
    void examplesAndUnrelatedChat() {
        for (var pattern : VerminPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            assertFalse(pattern.compiled().matcher("a player says You vacuumed a Fly!").matches());
            assertFalse(pattern.compiled().matcher("a player says you vacuumed a Fly").matches());
            assertFalse(pattern.compiled().matcher("Sell price: 400 Motes").matches());
            for (String example : MotesPatterns.ORB.examples()) assertFalse(pattern.compiled().matcher(example).matches());
        }
    }

    @Test
    void groups() {
        for (var kind : VerminBook.Kind.values()) {
            var kill = VerminPatterns.VACUUMED.compiled().matcher("You vacuumed an " + kind.display + ".");
            assertTrue(kill.matches());
            assertEquals(kind.display, kill.group("kind"));
            for (String word : new String[]{kind.display, kind.plural}) {
                var line = VerminPatterns.BIN_LINE.compiled().matcher("Vermin Bin: 1,247 " + word);
                assertTrue(line.matches());
                assertEquals("1,247", line.group("count"));
                assertEquals(kind, VerminBook.Kind.parse(line.group("kind")).orElseThrow());
            }
        }
        for (int n = 0; n <= 5; n++) {
            var stacks = VerminPatterns.STACKS.compiled().matcher("You have " + n + " Grubber Stack" + (n == 1 ? "" : "s"));
            assertTrue(stacks.matches());
            assertEquals("" + n, stacks.group("stacks"));
            var progress = VerminPatterns.PROGRESS.compiled().matcher("Total Progress: " + n * 20 + "%");
            assertTrue(progress.matches());
            assertEquals("" + n * 20, progress.group("percent"));
        }
        // SkyHanni's form allows a prefix and a trailing clause around the count.
        var framed = VerminPatterns.STACKS.compiled().matcher("McGrubber: You have 4 Grubber Stacks, giving bonus Motes!");
        assertTrue(framed.matches());
        assertEquals("4", framed.group("stacks"));
        assertFalse(VerminPatterns.STACKS.compiled().matcher("You have 12 Grubber Stacks").matches());
        assertTrue(VerminPatterns.AREA.compiled().matcher("Infested House").matches());
        assertFalse(VerminPatterns.AREA.compiled().matcher("Village Plaza").matches());
    }
}
