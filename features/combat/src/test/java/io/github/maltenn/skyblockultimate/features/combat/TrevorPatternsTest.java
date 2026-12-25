package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import static io.github.maltenn.skyblockultimate.features.combat.TrevorPatterns.*;

class TrevorPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni TrevorFeatures.kt", START, RETURN, TIMEOUT, ABOVE, BELOW, LEVEL, ZONE);
        catalog.observed("SkyHanni TrevorTracker.kt", KILL, DIED);
        catalog.observed("SkyHanni 9.8.0 ScoreboardPattern.kt and ScoreboardEventTrapper.kt", LOCATION, PELTS);
        catalog.observed("Skyblocker MushroomDesertGlowAdder.java and SkyHanni TrevorSolver.kt", ANIMAL);
        catalog.add(TIME, Confidence.UNVERIFIED, "no reference example, SkyHanni TrevorFeatures.kt checks prefix only");
        assertEquals(13, ALL.size());
        assertEquals(ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertTrue(ALL.contains(entry.declared()));
            assertEquals(entry.declared() == TIME ? Confidence.UNVERIFIED : Confidence.OBSERVED, entry.confidence());
            for (String example : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches(), example);
            }
        }
    }

    @Test
    void allStarts() {
        for (String rarity : List.of("TRACKABLE", "UNTRACKABLE", "UNDETECTED", "ENDANGERED", "ELUSIVE")) {
            for (String zone : TrevorZones.NAMES) {
                var m = START.compiled().matcher("[NPC] Trevor: You can find your " + rarity + " animal near the " + zone + ".");
                assertTrue(m.matches());
                assertEquals(rarity, m.group("rarity"));
                assertEquals(zone, m.group("zone"));
                assertTrue(ZONE.compiled().matcher(zone).matches());
            }
        }
        for (String species : List.of("Cow", "Pig", "Sheep", "Rabbit", "Chicken", "Horse")) {
            assertTrue(ANIMAL.compiled().matcher("Trackable " + species).matches());
        }
    }

    @Test
    void rejects() {
        for (String text : List.of("Party > Alice: [NPC] Trevor: You can find your ELUSIVE animal near the Oasis.",
                "[NPC] Trevor: Hello!", "[NPC] Trevor: You can find your SHINY animal near the Oasis.",
                "Killing the animal rewarded you pelts.", "The target is around blocks above, at a degrees angle!",
                "Cow", "Trackable", "Untrackable", "Trackablecow", "Pelts:", " Some Other Line")) {
            for (var pattern : ALL) assertFalse(pattern.compiled().matcher(text).matches(), text);
        }
    }
}
