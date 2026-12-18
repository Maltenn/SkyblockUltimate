package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RecordPatternsTest {
    @Test
    void separateGrades() {
        var junk = RecordPatterns.JUNK;
        for (String line : junk.examples()) {
            var match = junk.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(line.replace("♪ ", "").split(" CATCH!")[0], match.group("grade"));
            assertFalse(TreasurePatterns.TREASURE.compiled().matcher(line).matches());
        }
        assertTrue(junk.compiled().matcher("\uE025 " + junk.examples().getFirst()).matches());
        assertFalse(junk.compiled().matcher("GOOD CATCH! You caught 4x Enchanted Raw Fish!").matches());
        assertFalse(junk.compiled().matcher("Party > Bob: " + junk.examples().getFirst()).matches());
    }

    @Test
    void festivalVariants() {
        var end = RecordPatterns.FESTIVAL_ENDED.compiled();
        String shortLine = "FISHING FESTIVAL The festival has concluded!";
        assertTrue(end.matcher(shortLine).matches());
        assertTrue(end.matcher("★ FISHING FESTIVAL: The festival has concluded!").matches());
        assertTrue(end.matcher("★ " + RecordPatterns.FESTIVAL_ENDED.examples().getFirst()).matches());
        assertFalse(end.matcher("Party > Bob: " + shortLine).matches());
    }
}
