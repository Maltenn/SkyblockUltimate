package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ExperimentPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

class ExperimentPatternsTest {
    @Test void observedEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni ExperimentationTableApi.kt", TABLE, BOTTLES, OVER_TASK, STAKES,
                REWARDS_START, REWARDS_END, REWARD, BONUS_CLICKS, ULTRA_RARE, BOTTLE, BONUS_CHARGE);
        catalog.observed("SkyHanni ExperimentationTableApi.kt and Skyblocker ChronomatronSolver.java", ADDON);
        catalog.observed("SkyHanni ExperimentationTableApi.kt and CompactExperimentRewards.kt", CLAIMED, DROP);
        catalog.observed("SkyHanni ExperimentationTableApi.kt and ExperimentationXPOverlay.kt", ENCHANTING_XP);
        catalog.observed("Skyblocker ItemUtils.java and SkyHanni ItemResolutionQuery.kt", RNG_METER);
        assertEquals(ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) assertEquals(Confidence.OBSERVED, entry.confidence());
    }

    @Test void examplesAndDistinctContexts() {
        assertEquals(16, ALL.size());
        for (var p : ALL) for (var example : p.examples()) {
            assertTrue(p.compiled().matcher(example).matches(), example);
        }
        for (var group : List.of(List.of(TABLE, ADDON, BOTTLES, SuperpairsPatterns.TITLE, SuperpairsPatterns.OVER),
                List.of(CLAIMED, DROP, BONUS_CHARGE), List.of(ENCHANTING_XP, BOTTLE, SuperpairsPatterns.BOOK,
                SuperpairsPatterns.PET), List.of(STAKES, REWARDS_START, REWARDS_END, REWARD))) {
            for (var p : group) for (var other : group) for (var example : p.examples()) {
                assertEquals(p == other, other.compiled().matcher(example).matches(), example);
            }
        }
    }

    @Test void groups() {
        var m = REWARD.compiled().matcher(" +300,000 Enchanting Exp (Stakes)");
        assertTrue(m.matches());
        assertEquals("300,000 Enchanting Exp", m.group("reward"));
        assertEquals("Stakes", m.group("source"));
        for (String line : List.of(" + Growth VI", " +Growth VI", " + [Lvl 1] Guardian")) {
            assertTrue(m.reset(line).matches());
            assertEquals(line.endsWith("Guardian") ? "Guardian" : "Growth VI", m.group("reward"));
        }
        for (String line : List.of(" +Metaphysical Serum", "+[Lvl 1] Guardian")) {
            var chat = DROP.compiled().matcher(line);
            assertTrue(chat.matches());
            assertEquals(line.substring(line.indexOf('+') + 1).replace("[Lvl 1] ", ""), chat.group("reward"));
        }
        for (String amount : List.of("6.5k", "42,000", "131k")) {
            var xp = ENCHANTING_XP.compiled().matcher(amount + " Enchanting Exp");
            assertTrue(xp.matches());
            assertEquals(amount, xp.group("amount") + xp.group("unit"));
        }
        for (String line : BONUS_CHARGE.examples()) {
            var charge = BONUS_CHARGE.compiled().matcher(line);
            assertTrue(charge.matches());
            assertTrue(line.endsWith("(" + charge.group("charge") + "/3)"));
        }
    }
}
