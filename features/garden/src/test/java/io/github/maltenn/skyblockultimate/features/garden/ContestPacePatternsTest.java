package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestPacePatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ContestPacePatternsTest {
    @Test void cleanedExamplesAndAliases() {
        assertEquals(5, ALL.stream().map(p -> p.key()).distinct().count());
        for (var pattern : ALL) for (String example : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        var line = CROP.compiled().matcher("  Melon Slice 18m17s");
        assertTrue(line.matches());
        assertEquals("Melon", ContestPace.crop(line.group("crop")));
        assertEquals("Melon", ContestPace.crop("Melon"));
        assertEquals("Cocoa Beans", ContestPace.crop(" Cocoa  Beans "));
        assertEquals("", ContestPace.crop("Spooky Festival"));
        assertTrue(TOP.compiled().matcher("  Wheat Top 8%").matches());
        assertTrue(COLLECTED.compiled().matcher("Collected: 1,240,000").matches());
    }

    @Test void unrelatedLines() {
        assertFalse(COLLECTED.compiled().matcher("Collected: 2,502 pelts").matches());
        assertFalse(COLLECTED.compiled().matcher("Total Collected: 1,035,865").matches());
        assertFalse(COLLECTED.compiled().matcher("Collected 1,2").matches());
        assertFalse(CROP.compiled().matcher("Starts In: 8m").matches());
        assertFalse(CROP.compiled().matcher("○ Mushroom").matches());
        assertFalse(BRACKET.compiled().matcher("Party > Alice: GOLD with 5").matches());
        assertFalse(TOP.compiled().matcher("○ Wheat").matches());
    }
}
