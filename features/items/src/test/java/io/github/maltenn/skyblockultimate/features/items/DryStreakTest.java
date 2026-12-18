package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static io.github.maltenn.skyblockultimate.features.items.ExperimentTask.*;
import static io.github.maltenn.skyblockultimate.features.items.SuperpairsTier.*;

class DryStreakTest {
    @Test void winningAttemptCounts() {
        var dry = new DryStreak(new ExperimentBookTest.Counters());
        dry.claimed(CHRONOMATRON, HIGH, 50, List.of(), Instant.EPOCH);
        assertEquals(0, dry.attempts());
        dry.claimed(SUPERPAIRS, HIGH, 100, List.of(), Instant.EPOCH);
        dry.seen("Smite VII");
        assertEquals(1, dry.missed());
        assertEquals(1, dry.byTier().get(HIGH));
        var end = dry.claimed(SUPERPAIRS, SUPREME, 200, List.of("Growth VII"), Instant.ofEpochSecond(30)).orElseThrow();
        assertEquals(2, end.attempts());
        assertEquals(350, end.xp());
        assertEquals(0, dry.attempts());
        assertEquals(0, dry.xp());
        assertEquals(0, dry.byTier().get(HIGH));
        assertEquals("Growth VII", dry.last());
        assertEquals(30, dry.lastAt());
        dry.claimed(SUPERPAIRS, HIGH, 5, List.of("Experiment the Fish"), Instant.EPOCH);
        assertEquals(2, dry.best());
    }
}
