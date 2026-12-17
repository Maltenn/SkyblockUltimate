package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import org.junit.jupiter.api.Test;

class StormGateTest {
    private final StormGate gate = new StormGate();

    private StormGate.Result sample(long millis, long seen) {
        return gate.update(millis, new Stats(0, 0, 0, 0, 0, 60, true, seen, seen / 4, seen / 10, true),
                true, 200, 2);
    }

    @Test
    void holdWindowAndLinger() {
        assertNull(sample(0, 500).share());
        assertFalse(sample(500, 600).storm());
        assertFalse(sample(1499, 800).storm());
        var start = sample(1500, 800);
        assertTrue(start.started());
        assertEquals(200, start.rate());
        assertEquals(25L, start.share());
        assertEquals(50, start.dropped());
        assertEquals(20, start.blocks());
        assertFalse(sample(2000, 900).started());
        assertTrue(sample(2500, 900).storm());
        assertTrue(sample(4499, 900).storm());
        var end = sample(4500, 900);
        assertTrue(end.ended());
        assertEquals(3, end.seconds());
        assertEquals(200, end.peak());
        assertNull(sample(7000, 900).share());
    }

    @Test
    void interruptedEntryAndReset() {
        sample(0, 0);
        sample(500, 100);
        sample(1000, 100);
        assertFalse(sample(1500, 300).storm());
        assertTrue(sample(2500, 500).storm());
        var reset = sample(3000, 10);
        assertFalse(reset.storm());
        assertEquals(0, reset.rate());
        assertNull(reset.share());
    }
}
