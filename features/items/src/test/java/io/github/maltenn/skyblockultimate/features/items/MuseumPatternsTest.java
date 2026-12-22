package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.*;
import java.util.List;
import static io.github.maltenn.skyblockultimate.features.items.MuseumPatterns.*;

class MuseumPatternsTest {
    @Test void evidenceAndWholeLines() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni EstimatedItemValue.kt", PAGE, ARMOR);
        catalog.observed("Skyblocker MuseumItemCache.java", CONFIRM);
        catalog.observed("SkyHanni BitsApi.kt", REWARDS, MILESTONE);
        catalog.observed("SkyHanni MuseumCategoryHighlighter.kt and 2026-12-14_09-51-05", COUNTS);
        for (var pattern : List.of(SPECIAL, CORE, TASK, XP)) {
            catalog.add(pattern, Confidence.VERIFIED, "2026-12-14_09-51-05");
        }
        catalog.observed("SkyOcean MuseumRepoData.kt", SLOT, SET);
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) {
            for (String example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
            if (pattern == SLOT) continue; // takes any name and only drops the mark
            for (String bad : List.of("Your Museum", "Alex's Museum", "Click to see Museum Rewards!",
                    "20/52", "✖ Museum Donations", "Armor Sets", "Items Donated: 1.2", "Milestone: 1/")) {
                assertFalse(catalog.compiled(pattern).matcher(bad).matches(), bad);
            }
        }
        for (String bad : List.of("Museum Donations", "Confirm Donation")) {
            assertFalse(PAGE.compiled().matcher(bad).matches());
        }
    }
}
