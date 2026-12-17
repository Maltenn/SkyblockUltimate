package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : SearchPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var prompt = SearchPatterns.PROMPT.compiled().asMatchPredicate();
        assertTrue(prompt.test("ENTER Query"));
        assertTrue(prompt.test("sEaRcH for item"));
        for (String s : List.of("Enter amount", "Enter price", "", "^^^^", "Aspect of the End", "Research")) {
            assertFalse(prompt.test(s), s);
        }
        var marks = SearchPatterns.MARKS.compiled().asMatchPredicate();
        assertTrue(marks.test("^^^"));
        assertTrue(marks.test(" ^ ^ ^ "));
        assertFalse(marks.test("^ here"));
    }
}
