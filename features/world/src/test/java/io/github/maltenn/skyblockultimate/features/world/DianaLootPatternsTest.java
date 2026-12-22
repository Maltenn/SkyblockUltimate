package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaLootPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class DianaLootPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni DianaProfitTracker.kt diana.chat.coins.colorless", COINS);
        for (var pattern : List.of(DYE, FISH))
            catalog.add(pattern, Confidence.UNVERIFIED, "SBO Tracker.kt, no example strings");
        for (var entry : catalog.entries()) {
            var pattern = entry.declared();
            assertEquals(pattern == COINS ? Confidence.OBSERVED : Confidence.UNVERIFIED, entry.confidence());
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches());
                assertFalse(catalog.compiled(pattern).matcher("Party > A: " + example).matches());
            }
            assertFalse(catalog.compiled(pattern).matcher("Wow! You dug out a Minos Hunter!").matches());
        }
        assertTrue(COINS.compiled().matcher("Wow! You dug out 1,234.50 coins!").matches());
    }
}
