package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LaserTimingTest {
    @Test
    void medianUsesOnlyLastFiveValidLengths() {
        var timing = new LaserTiming();
        timing.add(20);
        timing.add(2.9);
        timing.add(20.1);
        timing.add(Double.NaN);
        assertFalse(timing.learned());
        assertEquals(8.5, timing.length(85));
        timing.add(18);
        assertTrue(timing.learned());
        assertEquals(15, timing.length(80));
        timing.add(3);
        timing.add(6);
        assertEquals(12, timing.length(80));
        timing.add(10);
        timing.add(7);
        assertEquals(7, timing.length(80));
        timing.add(3);
        timing.add(3);
        assertEquals(6, timing.length(80));
        timing.add(3);
        assertEquals(4, timing.length(80));
    }
}
