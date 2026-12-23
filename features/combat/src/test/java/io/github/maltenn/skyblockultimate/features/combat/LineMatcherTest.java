package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LineMatcherTest {
    private static final TextPattern COUNT = TextPattern.anchored("menu.combat.test_line_matcher", "Kills: ",
            "Kills: (?<kills>\\d+)", "Kills: 12");

    @Test
    void readsLineAfterLineAndSkipsTheRest() {
        var lines = new LineMatcher(COUNT);
        assertEquals("12", lines.match("Kills: 12").group("kills"));
        assertNull(lines.match("Deaths: 3"));
        assertNull(lines.match("Kills: many"));
        assertEquals("7", lines.match("Kills: 7").group("kills"));
        assertEquals("7", LineMatcher.once(COUNT, "Kills: 7").group("kills"));
        assertNull(LineMatcher.once(COUNT, "Deaths: 3"));
        assertTrue(lines.any(List.of("", "  Kills: 7 ")));
        assertFalse(lines.any(List.of("", "Deaths: 3")));
    }

    /** A corrected wording may have lost the literal, and one switched off matches nothing. */
    @Test
    void followsCorrectionsWhileInUse() {
        var lines = new LineMatcher(COUNT);
        var title = new TitleMatch(COUNT);
        assertTrue(lines.matches("Kills: 12"));
        assertFalse(title.test("Slain 12"));
        try {
            TextPattern.applyRemote(Map.of(COUNT.key(), new PatternOverride("Slain (?<kills>\\d+)", List.of("Slain 4"))),
                    ignored -> false);
            assertEquals("12", lines.match("Slain 12").group("kills"));
            assertEquals("12", LineMatcher.once(COUNT, "Slain 12").group("kills"));
            assertFalse(lines.matches("Kills: 12"));
            assertTrue(title.test("Slain 12"));
            TextPattern.applyRemote(Map.of(), COUNT.key()::equals);
            assertFalse(lines.matches("Kills: 12"));
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        assertTrue(lines.matches("Kills: 12"));
        assertFalse(title.test("Slain 12"));
    }
}
