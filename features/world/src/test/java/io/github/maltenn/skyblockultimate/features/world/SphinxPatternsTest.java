package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.SphinxPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class SphinxPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        String skysoft = " and Skysoft DianaSphinxAnswerHighlighter.kt";
        catalog.observed("SBO SphinxChatHider.kt" + skysoft, HEADER, FOOTER, RESULT);
        catalog.observed("SBO SphinxSolver.kt" + skysoft, OPTION);
        assertEquals(15, ENTRIES.size());
        for (var e : ENTRIES) {
            catalog.observed("SBO SphinxQuestions.kt" + skysoft, e.question(), e.answer());
            String q = e.question().examples().getFirst();
            assertTrue(e.question().compiled().matcher("  " + q.toLowerCase(Locale.ROOT) + " ").matches());
            assertFalse(e.question().compiled().matcher("Party > Bob: " + q).matches());
            for (String letter : List.of("A", "B", "C")) {
                for (var other : ENTRIES) {
                    var m = e.answer().compiled().matcher("  " + letter + ") " + other.expected() + "  ");
                    assertEquals(e == other, m.matches());
                    if (e == other) assertEquals(letter, m.group("letter"));
                }
            }
            assertFalse(e.answer().compiled().matcher("   B) Divine Gift").matches());
            assertFalse(e.answer().compiled().matcher("   B) Mythic").matches());
        }
        assertEquals(34, ALL.size());
        for (var p : ALL)
            for (String line : p.examples()) assertTrue(catalog.compiled(p).matcher(line).matches(), line);
        for (var e : catalog.entries()) assertEquals(Confidence.OBSERVED, e.confidence());
    }

    @Test
    void boundaries() {
        for (String line : List.of("Question 1", "[NPC] Sphinx: Question", "Sphinx Question 1/3",
                "D) Slime", "   A)", "A)   ", "Party > Bob: A) Slime", "ⓐ Slime",
                "Click your response to answer", "Party > Bob: Right answer!", "Right answer"))
            for (var p : ALL) assertFalse(p.compiled().matcher(line).matches(), line);
        var option = OPTION.compiled().matcher("   B) Mushroom Desert  ");
        assertTrue(option.matches());
        assertEquals("B", option.group("letter"));
        assertEquals("Mushroom Desert", option.group("text"));
        for (String verdict : List.of("Right", "Wrong")) {
            var m = RESULT.compiled().matcher(verdict + " answer!\nmore");
            assertTrue(m.matches());
            assertEquals(verdict, m.group("verdict"));
        }
    }
}
