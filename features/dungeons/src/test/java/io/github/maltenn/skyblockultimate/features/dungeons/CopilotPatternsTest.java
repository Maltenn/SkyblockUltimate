package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.DungeonCopilotPatterns;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.*;
import java.util.List;

class CopilotPatternsTest {
    @Test void evidence() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni DungeonCopilot.kt", DungeonCopilotPatterns.COUNTDOWN, DungeonCopilotPatterns.READY);
        assertEquals(2, catalog.entries().size());
        for (var entry : catalog.entries()) assertEquals(Confidence.OBSERVED, entry.confidence());
        for (var cue : List.of(DungeonCopilotPatterns.COUNTDOWN, DungeonCopilotPatterns.READY)) {
            for (String example : cue.examples()) {
                assertTrue(catalog.compiled(cue).matcher(example).matches());
                assertFalse(catalog.compiled(cue).matcher(example + " more").matches());
            }
        }
    }

    @Test void wholePlayer() {
        for (String name : List.of("Player1", "Player12")) {
            var match = DungeonCopilotPatterns.READY.compiled().matcher(name + " is now ready!");
            assertTrue(match.matches());
            assertEquals(name, match.group("player"));
        }
    }
}
