package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class TrophyCatalogTest {
    @Test
    void catalogueAndSharedCatchGrammar() {
        var keys = new HashSet<String>();
        assertEquals(18, TrophyCatalog.all().size());
        for (var fish : TrophyCatalog.all()) {
            assertTrue(keys.add(fish.key()));
            assertTrue(fish.key().matches("[a-z]+(?:_[a-z0-9]+)*"));
            assertEquals(fish, TrophyCatalog.byName(fish.legacyKey()).orElseThrow());
            for (int i = 1; i < 4; i++) assertTrue(fish.fillet().get(i) > fish.fillet().get(i - 1));
            String article = fish.name().startsWith("O") ? "an " : "a ";
            String line = "TROPHY FISH! You caught " + article + fish.name() + " BRONZE.";
            var match = FishingTracker.TROPHY.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(fish.name().replace('-', ' '), match.group("fish").replace('-', ' '));
            assertEquals(fish, TrophyCatalog.byName(match.group("fish")).orElseThrow());
        }
    }

    /** docs/game/guides/fishing.md; -1 stands for the two whose chance is not a fixed number. */
    @Test
    void baseChances() {
        var chances = new java.util.TreeMap<Double, Integer>();
        for (var fish : TrophyCatalog.all()) chances.merge(fish.baseChance(), 1, Integer::sum);
        assertEquals(java.util.Map.of(-1d, 2, 2d, 4, 4d, 2, 8d, 2, 10d, 1, 15d, 1, 20d, 3, 25d, 2, 30d, 1), chances);
        assertEquals(4, TrophyCatalog.byKey("volcanic_stonefish").orElseThrow().baseChance());
    }
}
