package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProtectorStageTest {
    private final ProtectorStage stage = new ProtectorStage();
    private final Instant now = Instant.EPOCH;

    @Test
    void tremorsNeedABaselineAndStopAtFour() {
        assertNull(stage.tremor(now));
        assertNull(stage.stage());
        stage.tab("3", now);
        assertNull(stage.tab("3", now));
        stage.tremor(now);
        assertEquals(4L, stage.stage());
        assertNull(stage.tremor(now));
        stage.rising(now);
        assertEquals(5L, stage.stage());
        assertEquals("imminent", stage.phase());
        assertNull(stage.tremor(now));
    }

    @Test
    void authoritativeHeadAndResultWindow() {
        stage.tab("1", now);
        var head = ProtectorSpots.head(new Vec3(-639, 8, -328)).orElseThrow();
        assertTrue(stage.head(head, now).spotChanged());
        assertEquals(4L, stage.stage());
        assertNull(stage.head(head, now));
        stage.risen(now);
        assertEquals(head.spot(), stage.spot().orElseThrow());
        assertEquals("alive", stage.phase());
        stage.down(now);
        assertNull(stage.tick(now.plusSeconds(14)));
        assertEquals("down", stage.phase());
        stage.tick(now.plusSeconds(15));
        assertEquals("resting", stage.phase());
        assertEquals(0L, stage.stage());
        assertTrue(stage.spot().isEmpty());
    }

    @Test
    void wordsAndBodyFallback() {
        long n = 0;
        for (String word : List.of("Resting", "Dormant", "Agitated", "Disturbed", "Awakening", "Summoned")) {
            stage.tab(word, now);
            assertEquals(n++, stage.stage());
            if (word.equals("Awakening")) assertEquals("imminent", stage.phase());
        }
        assertNull(stage.tab("Alive", now));
        stage.body(new Vec3(-677, 30, -332), now);
        assertEquals("North", stage.spot().orElseThrow().label());
        stage.body(new Vec3(-727, 5, -284), now);
        assertEquals("North", stage.spot().orElseThrow().label());
    }
}
