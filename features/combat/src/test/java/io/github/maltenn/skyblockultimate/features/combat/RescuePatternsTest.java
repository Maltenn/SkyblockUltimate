package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.RescuePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class RescuePatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        String prefix = "SkyHanni RescueMissionWaypoints.kt crimson.rescue.";
        catalog.observed(prefix + "recruiter", RECRUITER);
        catalog.observed(prefix + "start", START);
        catalog.observed(prefix + "caught", CAUGHT);
        catalog.observed(prefix + "cancel.timeout", TIMEOUT);
        catalog.observed(prefix + "cancel.afraid", AFRAID);
        catalog.observed(prefix + "cancel.run-away", LEFT);
        catalog.observed(prefix + "menu", TITLE);
        catalog.observed(prefix + "tier", TIER);
        catalog.observed("SkyHanni DailyQuestHelper.kt crimson.reputationhelper.quest.chat.completed", DONE);
        catalog.observed("SkyHanni CrimsonIsleReputationHelper.kt crimson.reputationhelper.tablist.quest-no-color", QUEST);
        assertEquals(10, catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertTrue(ALL.contains(entry.declared()));
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String line : entry.declared().examples())
                assertTrue(catalog.compiled(entry.declared()).matcher(line).matches(), line);
        }
    }

    @Test void groupsAndRejects() {
        for (int i = 0; i < 5; i++) {
            var match = TIER.compiled().matcher("ⓈⒶⒷⒸⒹ".charAt(i) + " Rescue Mission");
            assertTrue(match.matches());
            assertEquals("SABCD".substring(i, i + 1), letter(match.group("tier")));
        }
        var done = DONE.compiled().matcher(DONE.examples().getFirst());
        assertTrue(done.matches());
        assertEquals("rescue", done.group("type"));
        assertTrue(QUEST.compiled().matcher("✖ Rescue Mission x1").matches());
        for (String line : new String[]{"Party > Alice: [NPC] Undercover Agent: Here's what you need to do.",
                "[NPC] Rescue Recruiter: Hello!", " ✖ Slugfish x1", "Ⓒ Fetch Mission", "You completed your fishing quest!"})
            for (var pattern : ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }
}
