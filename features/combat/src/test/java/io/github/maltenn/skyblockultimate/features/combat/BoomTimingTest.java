package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoomTimingTest {
    @Test
    void medianOfLastFiveValidSamplesSurvivesStorage() {
        var timing = new BoomTiming();
        timing.add(1);
        for (double invalid : new double[]{.999, 10.001, Double.NaN, Double.POSITIVE_INFINITY}) timing.add(invalid);
        assertFalse(timing.learned());
        assertEquals(4.2, timing.length(42));
        timing.add(10);
        assertTrue(timing.learned());
        assertEquals(5.5, timing.length(42));
        for (double n : new double[]{2, 3, 4, 5}) timing.add(n);
        assertEquals(4, BoomTiming.decode(timing.encode()).length(42));
        assertEquals(5, timing.encode().split(",").length);
    }

    @Test
    void damagedLabels() {
        assertFalse(BoomTiming.decode(null).learned());
        assertFalse(BoomTiming.decode("x,,Infinity,NaN,0,11").learned());
        assertEquals(3, BoomTiming.decode("2,bad,4").length(50));
    }
}
