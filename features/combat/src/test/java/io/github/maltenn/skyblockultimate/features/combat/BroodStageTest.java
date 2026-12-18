package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BroodStage.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class BroodStageTest {
    @Test
    void orderedWords() {
        var clock = new BossClock();
        var stage = SLAIN;
        for (var word : List.of("Slain", "Dormant", "Soon", "Awakening", "Imminent", "Alive")) {
            assertEquals(stage, BroodStage.of(word).orElseThrow());
            assertEquals(stage, BroodStage.of(word + "!").orElseThrow());
            clock.brood(word, Instant.EPOCH, 30);
            assertEquals(clock.broodStage(), stage.id());
            stage = stage.next();
        }
        assertEquals(SLAIN, stage);
        assertEquals(SOON, BroodStage.of("sOoN!").orElseThrow());
        assertTrue(BroodStage.of("Unknown").isEmpty());
    }
}
