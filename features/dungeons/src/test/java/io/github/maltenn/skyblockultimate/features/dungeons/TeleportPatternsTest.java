package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class TeleportPatternsTest {
    @Test
    void catalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin DungeonEnums.kt", TeleportPatterns.ALL.toArray(TextPattern[]::new));
        var entry = catalog.entries().iterator().next();
        assertEquals(Confidence.OBSERVED, entry.confidence());
        assertEquals("Odin DungeonEnums.kt", entry.source());
        assertTrue(catalog.compiled(TeleportPatterns.PUZZLE).matcher("Teleport Maze ").matches());
    }

    @Test
    void onlyMazeNames() {
        var name = TeleportPatterns.PUZZLE;
        var line = DungeonText.PUZZLE.compiled().matcher("Teleport Maze: [✦] ");
        assertTrue(line.find());
        assertTrue(name.compiled().matcher(line.group("name")).matches());
        assertEquals("✦", line.group("state"));
        for (String s : name.examples()) assertTrue(name.compiled().matcher(s).matches());
        for (String s : List.of("Boulder", "Creeper Beams", "Ice Path", "Quiz", "Tic Tac Toe"))
            assertFalse(name.compiled().matcher(s).matches());
    }
}
