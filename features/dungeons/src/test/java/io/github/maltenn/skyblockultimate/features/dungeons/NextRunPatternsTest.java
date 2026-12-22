package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class NextRunPatternsTest {
    @Test void examples() {
        var catalog = new PatternCatalog();
        var pattern = NextRunPatterns.ENTERED;
        catalog.observed("SkyHanni dungeon.join, Odin DungeonQueue.kt enterRegex", pattern);
        assertEquals(Confidence.OBSERVED, catalog.entries().iterator().next().confidence());
        for (String text : pattern.examples()) {
            var match = catalog.compiled(pattern).matcher(text);
            assertTrue(match.matches());
            assertEquals("Chissl", match.group("player"));
            assertEquals(text.contains(" MM "), match.group("master") != null);
            assertEquals("Floor I", match.group("floor"));
        }
        var entrance = pattern.compiled().matcher("---\nAlex_1 entered The Catacombs, Entrance!\n----");
        assertTrue(entrance.matches());
        assertEquals("Entrance", entrance.group("floor"));
    }

    @Test void rejectsChat() {
        String line = "Chissl entered The Catacombs, Floor I!";
        for (String text : List.of("[MVP+] " + line, "[MVP+] Alex: " + line, "Party > [MVP+] Alex: " + line,
                "---\n[MVP+] Alex: " + line + "\n---", "---\nParty > [MVP+] Alex: " + line + "\n---")) {
            assertFalse(NextRunPatterns.ENTERED.compiled().matcher(text).matches());
        }
    }
}
