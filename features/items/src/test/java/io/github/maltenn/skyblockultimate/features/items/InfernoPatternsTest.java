package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class InfernoPatternsTest {
    @Test void observedExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni MinionFeatures.kt", InfernoPatterns.EMPTY);
        catalog.observed("NotEnoughUpdates-REPO items", InfernoPatterns.ANY_FUEL);
        catalog.observed("Skysoft items.json", InfernoPatterns.FUEL, InfernoPatterns.SPEED, InfernoPatterns.SPECIALTY);
        catalog.unverified(MinionPatterns.ACTION_TIME);
        for (var entry : catalog.entries()) {
            assertEquals(entry.declared() == MinionPatterns.ACTION_TIME ? Confidence.UNVERIFIED : Confidence.OBSERVED,
                    entry.confidence());
            for (var line : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(line).matches());
                assertFalse(catalog.compiled(entry.declared()).matcher("other " + line).matches());
            }
        }
        assertFalse(InfernoPatterns.SPECIALTY.compiled().matcher("Specialty amount: 1").matches());
    }
}
