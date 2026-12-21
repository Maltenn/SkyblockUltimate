package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CellsAlignmentPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class CellsAlignmentPatternsTest {
    @Test
    void wholeLinesAndCaptures() {
        var catalog = new PatternCatalog();
        catalog.observed("Coleweight gyroGui.js", RECEIVED, SELF, OTHERS);
        catalog.unverified(SINGULAR);
        for (var entry : catalog.entries()) {
            var pattern = catalog.compiled(entry.declared());
            for (var example : entry.declared().examples()) assertTrue(pattern.matcher(example).matches());
            for (var bad : List.of("", "Party > A: B casted Cells Alignment on you!",
                    "Guild > You aligned yourself!", "Name aligned yourself!", "Name aligned yourself! again",
                    "You aligned yourself! again", "You aligned 123 other players!",
                    "abcdefghijklmnopq casted Cells Alignment on you!")) {
                assertFalse(pattern.matcher(bad).find(), bad);
            }
        }
        var received = catalog.compiled(RECEIVED).matcher("[MVP++] A_2 casted Cells Alignment on you!");
        assertTrue(received.matches());
        assertEquals("A_2", received.group("name"));
        for (String n : List.of("1", "12")) {
            var others = catalog.compiled(OTHERS).matcher("You aligned " + n + " other players!");
            assertTrue(others.matches());
            assertEquals(n, others.group("count"));
        }
    }
}
