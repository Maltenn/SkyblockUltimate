package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuestPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class FactionQuestPatternsTest {
    @Test void observedExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni TabWidget.kt REPUTATION", KuudraKeyPatterns.HEADER);
        catalog.observed("SkyHanni CrimsonIsleReputationApi.kt tablistreputation", KuudraKeyPatterns.COUNT);
        catalog.observed("SkyHanni CrimsonIsleReputationHelper.kt tablist.quest-no-color", QUEST);
        catalog.observed("SkyHanni KuudraTier.kt quest.identifier", KUUDRA);
        catalog.observed("SkyHanni DailyQuestHelper.kt chat.completed", RescuePatterns.DONE);
        catalog.observed("SkyHanni DailyQuestHelper.kt townboard.completed", COMPLETE);
        catalog.observed("SkyHanni QuestLoader.kt category.name", PAGE);
        catalog.observed("SkyHanni DailyQuestHelper.kt townboard.minibossamount", MINIBOSS);
        catalog.observed("SkyHanni CrimsonMinibossRespawnTimer.kt", CrimsonPatterns.DOWN);
        assertEquals(9, catalog.entries().size());
        assertTrue(PAGE.compiled().matcher("FETCH").matches());
        assertFalse(PAGE.compiled().matcher("Rescue Mission").matches());
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String example : entry.declared().examples())
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches(), example);
        }
        assertEquals(19130L, KuudraKeyPatterns.reputation(List.of(" 19,130")));
        assertEquals(635L, KuudraKeyPatterns.reputation(List.of(" 635")));
        assertEquals(1234567L, KuudraKeyPatterns.reputation(List.of("   1,234,567")));
        assertFalse(KuudraKeyPatterns.HEADER.compiled().matcher("▶ Mage Reputation").matches());
        assertFalse(QUEST.compiled().matcher(" ✖ ").matches());
        assertFalse(RescuePatterns.DONE.compiled().matcher("Party > Alex: " + RescuePatterns.DONE.examples().getLast()).matches());
        for (var tier : KeyTier.values())
            assertTrue(KUUDRA.compiled().matcher("kill kuudra " + tier + " tier").matches());
        for (var line : MINIBOSS.examples()) {
            var m = MINIBOSS.compiled().matcher(line);
            assertTrue(m.matches());
            assertEquals(line.contains(" 2") ? "2" : "1", m.group("amount"));
        }
    }
}
