package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProtectorPatternsTest {
    @Test
    void catalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("Skyblocker TheEnd.java", ProtectorPatterns.TREMOR, ProtectorPatterns.RISING,
                ProtectorPatterns.RISEN);
        catalog.observed("SkyHanni DragonFeatures.kt (protector chat.end.boss)", ProtectorPatterns.DOWN);
        catalog.observed("SkyHanni DragonFeatures.kt (chat.end.zealot)", ProtectorPatterns.ZEALOTS);
        catalog.observed("SkyHanni DragonFeatures.kt (chat.end.position)", EndFightPatterns.YOUR_DAMAGE);
        catalog.observed("SkyHanni DragonFeatures.kt (chat.end.place)", EndFightPatterns.DAMAGER);
        catalog.observed("SkyHanni 9.8.0 ScoreboardPattern.kt (bosshp)", EndFightPatterns.BOSS_HP);
        catalog.observed("SkyHanni 9.8.0 ScoreboardPattern.kt (bossdamage)", EndFightPatterns.DAMAGE);
        catalog.observed("SkyHanni DragonFeatures.kt (tablist-nocolor.fight.player)", EndFightPatterns.TAB_DAMAGE);
        assertEquals(ProtectorPatterns.ALL.size() + EndFightPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            var pattern = entry.declared();
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
        }
    }

    @Test
    void examplesAndDragonExclusion() {
        for (var pattern : ProtectorPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        assertFalse(ProtectorPatterns.DOWN.compiled().matcher("PROTECTOR DRAGON DOWN!").matches());
    }
}
