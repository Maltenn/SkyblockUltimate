package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.mining.MiningWeightPatterns.*;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

class MiningWeightPatternsTest {
    @Test
    void evidence() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni SkillExperience.kt inventory and Your Skills recording 2026-12-14", SKILL);
        catalog.observed("SkyHanni SkillApi.kt skill.menu.maxreached", MAX);
        catalog.observed("SkyHanni CollectionApi.kt counter.new", COUNTER);
        catalog.observed("SkyHanni CollectionApi.kt singlecounter.new", TOTAL);
        catalog.observed("SkyHanni CollectionApi.kt playercounter.new", MEMBER);
        catalog.observed("SkyHanni SkillApi.kt onUpdateMax", REACHED);
        catalog.observed("SkyHanni CollectionApi.kt Co-op Contributions", COOP);
        for (var pattern : ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        rejects(SKILL, "Mining Stats", "Mining XP Boost III", "Mining Collections", "Mining Skill");
        rejects(COUNTER, "Progress to Level LV: 93.5%", "Stored: 0/22.2k");
        rejects(TOTAL, "Total Collected: ", "Total Collected: 1.4M");
        rejects(COOP, "Co-op Contributions");
        rejects(MEMBER, "Total Collected: 1,371,960", "Progress to Glacite VIII: 62%", "View all your Mithril Collection");
        rejects(MAX, "Max Skill level reached");
    }

    private static void rejects(TextPattern pattern, String... lines) {
        for (String line : lines) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }
}
