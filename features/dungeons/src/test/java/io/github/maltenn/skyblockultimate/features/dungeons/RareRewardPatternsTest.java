package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RareRewardPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class RareRewardPatternsTest {
    @Test
    void catalogueAndExamples() {
        var catalogue = new PatternCatalog();
        catalogue.observed("Skyblocker DungeonsSpecialEffects.java", OWN, PLAIN);
        catalogue.observed("SkyHanni ChatFilter.kt", PARTY);
        assertEquals(3, catalogue.entries().size());
        assertEquals(3, ALL.stream().map(p -> p.key()).distinct().count());
        for (var entry : catalogue.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            var pattern = entry.declared();
            for (String example : pattern.examples()) {
                var match = catalogue.compiled(pattern).matcher(example);
                assertTrue(match.matches());
                assertEquals(pattern == PLAIN ? example.strip() : "Recombobulator 3000", match.group("item"));
                if (pattern == PARTY) {
                    assertEquals("Leebys", match.group("player"));
                    assertEquals("Obsidian", match.group("tier"));
                }
                assertEquals(1, ALL.stream().filter(p -> p.compiled().matcher(example).matches()).count());
                // ChatAlerts.RARE_DROP requires this literal for every kind of mob drop.
                assertFalse(example.contains(" DROP!"));
            }
        }
    }

    @Test
    void rejectsChatSummaryAndEverydayMobDrops() {
        for (String line : List.of("Party > Leebys: RARE REWARD! Necron's Handle", "   Team Score: 300 (S+)",
                "RARE DROP! Recombobulator 3000", "RARE REWARD!", "   RARE REWARD! ",
                "RARE DROP! Enchanted Ender Pearl (+120% ✯ Magic Find)", "CRAZY RARE DROP! Judgement Core",
                "RARE REWARD! Leebys found a Sword in their Coal Chest!", "  Necron's Handle")) {
            for (var p : ALL) assertFalse(p.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void toleratesGlyphRankAndArticle() {
        for (String tier : ChestProfitPatterns.TIERS) {
            var match = PARTY.compiled().matcher("\uE01A RARE REWARD! [MVP++] A_2 found an Apple in their "
                    + tier + " Chest!");
            assertTrue(match.matches());
            assertEquals("Apple", match.group("item"));
            assertEquals("A_2", match.group("player"));
            assertEquals(tier, match.group("tier"));
        }
        assertTrue(OWN.compiled().matcher("     \uE01A RARE REWARD!  Shadow Warp").matches());
    }
}
