package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class FarmWeightPatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        catalog.add(SKILL, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(SKILL, "Farming Collections", "Farming Fortune", "+1 Farming Level Cap", "Farming Stats");
        catalog.add(COUNTER, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(COUNTER, "Progress to Level LV: 63.8%", "Stored: 0/22.2k");
        catalog.add(TOTAL, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(TOTAL, "Total Collected: ", "Total Collected: 1.4M");
        catalog.add(COOP, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(COOP, "Co-op Contributions");
        catalog.add(MEMBER, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(MEMBER, "Total Collected: 1,371,960", "View all your Cactus Collection");
        catalog.add(MINION, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(MINION, "Crafted Minions", "Cobblestone Minion", "Wheat Minion XII");
        catalog.add(MINION_TIER, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(MINION_TIER, "Tier XII", "Click to view recipes!");
        catalog.unverified(FAMILY);
        reject(FAMILY, "", "Your Island", "The Garden Pests");
        catalog.observed("SkyHanni BestiaryApi.kt, PestType.kt", PEST);
        reject(PEST, "[Lv1] Beetle", "Garden", "Go Back");
        catalog.add(KILLS, Confidence.VERIFIED, "SBU raw recording 2026-12-14_09-51-05");
        reject(KILLS, "Kills: ");
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) for (String example : pattern.examples())
            assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
    }

    private static void reject(TextPattern pattern, String... lines) {
        for (String line : lines) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }
}
