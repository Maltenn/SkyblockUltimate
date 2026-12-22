package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class FarmWeightPatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni SkillApi.kt skill.menu.name", SKILL);
        reject(SKILL, "Farming Collections", "Farming Fortune", "+1 Farming Level Cap", "Farming Stats");
        catalog.observed("SkyHanni CollectionApi.kt counter.new", COUNTER);
        reject(COUNTER, "Progress to Level LV: 63.8%", "Stored: 0/22.2k");
        catalog.observed("SkyHanni CollectionApi.kt singlecounter.new", TOTAL);
        reject(TOTAL, "Total Collected: ", "Total Collected: 1.4M");
        catalog.observed("SkyHanni CollectionApi.kt", COOP);
        reject(COOP, "Co-op Contributions");
        catalog.observed("SkyHanni CollectionApi.kt playercounter.new", MEMBER);
        reject(MEMBER, "Total Collected: 1,371,960", "View all your Cactus Collection");
        catalog.observed("SkyOcean MinionStorage.kt", MINION);
        reject(MINION, "Crafted Minions", "Cobblestone Minion", "Wheat Minion XII");
        catalog.observed("Skyblocker MinionWidget.java, SkyOcean MinionStorage.kt", MINION_TIER);
        reject(MINION_TIER, "Tier XII", "Click to view recipes!");
        catalog.observed("SkyHanni BestiaryApi.kt, PestType.kt", PEST);
        reject(PEST, "[Lv1] Beetle", "Garden", "Go Back");
        catalog.observed("SkyHanni BestiaryApi.kt", KILLS);
        reject(KILLS, "Kills: ");
        assertEquals(ALL.size(), catalog.entries().size());
        for (var pattern : ALL) for (String example : pattern.examples())
            assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
    }

    private static void reject(TextPattern pattern, String... lines) {
        for (String line : lines) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }
}
