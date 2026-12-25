package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class BreakerPatternsTest {
    @Test
    void evidenceAndExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin BreakerDisplay.kt chargesRegex", BreakerPatterns.CHARGES);
        catalog.observed("Skyblocker DungeonBreakerFilter.java", BreakerPatterns.EMPTY);
        catalog.add(BreakerPatterns.RECHARGE, Confidence.VERIFIED, "our recording (Auctions Browser)");
        assertEquals(3, catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(entry.declared() == BreakerPatterns.RECHARGE ? Confidence.VERIFIED : Confidence.OBSERVED,
                    entry.confidence());
        }
        for (var pattern : BreakerPatterns.ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var line : pattern.examples()) {
                var match = catalog.compiled(pattern).matcher(line);
                assertTrue(match.matches(), line);
                if (pattern == BreakerPatterns.CHARGES) {
                    assertEquals("20", match.group("max"));
                    assertTrue(line.startsWith("Charges: " + match.group("charges") + "/"));
                }
            }
        }
    }

    @Test
    void rejectsUnrelatedLines() {
        for (var line : List.of("Charges: x/20⸕", "Charges: 2/20 extra", "Regains 1 charge every 2s",
                "A mystical force prevents you from digging that block!",
                "A mystical force prevents you digging in this room!", "A mystical force prevents you digging there!",
                "A mystical force prevents you from digging in this room!",
                "A mystical force prevents you from digging there!", "Party > You don't have enough charges to break this block right now!")) {
            for (var pattern : BreakerPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches());
        }
    }
}
