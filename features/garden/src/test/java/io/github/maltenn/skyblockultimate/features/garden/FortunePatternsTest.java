package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import static io.github.maltenn.skyblockultimate.features.garden.FortunePatterns.*;

class FortunePatternsTest {
    @Test void catalogueEvidenceAndStrippedGlyphs() {
        assertSame(StatPatterns.STAT, LorePatterns.STAT);
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni FarmingFortuneDisplay.kt tablist.cropspecific-no-color, CropType.kt", CROP);
        for (var pattern : ALL) if (pattern != CROP) {
            catalog.add(pattern, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        }
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (var example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
                String stripped = example.replace("\uE051", "").replace("\uE019", "").replace("\uE07F", "");
                assertTrue(pattern.compiled().matcher(stripped).matches(), stripped);
            }
        }
    }

    @Test void rejectsOtherStats() {
        assertFalse(CROP.compiled().matcher(" Farming Fortune: \uE051297").matches());
        for (var pattern : ALL) {
            assertFalse(pattern.compiled().matcher(" \uE02B Overbloom 38").matches());
            if (pattern != CHANCE) assertFalse(pattern.compiled().matcher(" \uE019 Bonus Pest Chance 118%").matches());
        }
        assertTrue(FortuneRead.gear(List.of("Mining Fortune: +10", "Foraging Fortune: +92 (+5) (+20) (+10)")).stats().isEmpty());
    }
}
