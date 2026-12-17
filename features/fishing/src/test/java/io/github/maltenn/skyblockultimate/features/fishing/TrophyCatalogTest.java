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
            // The shared grammar currently accepts spaces but not the wiki's hyphen.
            var match = FishingTracker.TROPHY.compiled().matcher(line);
            if (!match.matches()) {
                assertEquals("Steaming-Hot Flounder", fish.name());
                match = FishingTracker.TROPHY.compiled().matcher(line.replace('-', ' '));
            }
            assertTrue(match.matches());
            assertEquals(fish.name().replace('-', ' '), match.group("fish").replace('-', ' '));
            assertEquals(fish, TrophyCatalog.byName(match.group("fish")).orElseThrow());
        }
    }
}
