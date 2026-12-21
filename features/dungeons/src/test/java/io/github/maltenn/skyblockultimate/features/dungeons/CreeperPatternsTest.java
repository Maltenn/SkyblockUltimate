package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class CreeperPatternsTest {
    @Test
    void catalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin DungeonEnums.kt", CreeperPatterns.ALL.toArray(TextPattern[]::new));
        var entry = catalog.entries().iterator().next();
        assertEquals(Confidence.OBSERVED, entry.confidence());
        assertEquals("Odin DungeonEnums.kt", entry.source());
        assertTrue(catalog.compiled(CreeperPatterns.PUZZLE).matcher("Creeper Beams").matches());
    }

    @Test
    void onlyBeamNames() {
        var name = CreeperPatterns.PUZZLE;
        for (String s : name.examples()) assertTrue(name.compiled().matcher(s).matches());
        for (String s : List.of("Boulder", "Creeper", "Ice Fill", "Tic-Tac-Toe"))
            assertFalse(name.compiled().matcher(s).matches());
    }
}
