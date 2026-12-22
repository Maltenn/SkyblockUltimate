package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class FannPatternsTest {
    @Test
    void observedPlainLinesWithPadding() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni FannCost.kt", FannPatterns.ALL.toArray(TextPattern[]::new));
        assertEquals(9, catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            var pattern = entry.declared();
            for (String line : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher("  " + line + " ").matches(), line);
                assertFalse(catalog.compiled(pattern).matcher(line + " extra").matches(), line);
            }
            for (String line : List.of("Training Weights", "Dwarven Training X", "Pets", "500 Bits Shop",
                    "Coins: 5", "Free")) {
                assertFalse(catalog.compiled(pattern).matcher(line).matches(), line);
            }
        }
    }
}
