package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Keeps docs/game-state.md's pattern table in step with the code. */
class GameStateDocTest {
    @Test
    void theDocListsEveryPatternWithItsConfidence() throws IOException {
        String doc = Files.readString(Path.of("..", "docs", "game-state.md"));
        List<String> missing = new ArrayList<>();
        for (PatternCatalog.Entry entry : new ReplayHarness().session().patterns().entries()) {
            String row = "| `" + entry.declared().key() + "` | " + entry.confidence().name().toLowerCase(Locale.ROOT) + " |";
            if (!doc.contains(row)) {
                missing.add(row);
            }
        }
        assertEquals(List.of(), missing, "add or update these rows in docs/game-state.md");
    }
}
