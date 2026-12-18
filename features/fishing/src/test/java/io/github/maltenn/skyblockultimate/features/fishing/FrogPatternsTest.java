package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FrogPatternsTest {
    @Test
    void examplesAndBoundaries() {
        for (var pattern : FrogPatterns.ALL) for (String line : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(line).matches(), line);
            pattern.anchor().ifPresent(anchor -> assertTrue(line.contains(anchor)));
        }
        for (String frog : FrogPatterns.CATCH.examples()) {
            assertFalse(FishingTracker.TROPHY.compiled().matcher(frog).matches());
        }
        for (String fish : FishingTracker.TROPHY.examples()) {
            assertFalse(FrogPatterns.CATCH.compiled().matcher(fish).matches());
        }
        assertFalse(FrogPatterns.CATCH.compiled().matcher("TROPHY FISH! You caught Blobfish BRONZE!").matches());
        assertFalse(FrogPatterns.CATCH.compiled().matcher("Party > Bob: TROPHY FROG! You caught a Common Frog BRONZE.").matches());
    }

    @Test
    void discoveryGroups() {
        for (var tier : TrophyTier.values()) {
            var m = FrogPatterns.DISCOVERY.compiled().matcher("NEW DISCOVERY:  Cave Frog  " + tier);
            assertTrue(m.matches());
            assertEquals("Cave Frog", m.group("name"));
            assertEquals(tier.name(), m.group("tier"));
        }
    }
}
