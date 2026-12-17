package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BeaconTimingTest {
    private final BeaconTiming timing = new BeaconTiming();

    private void row(boolean own, int speed, long... times) {
        int slot = 0;
        for (long time : times) timing.update(own, slot++, time, false, speed);
    }

    @Test
    void twoIntervalsBeforeDirectionAndMeasuredAfterCalibration() {
        row(true, 2, 0, 100, 600);
        row(false, 2, 0, 100, 400);
        assertEquals("timing", timing.answer().confidence());
        timing.update(false, 3, 700, false, 2);
        assertEquals("faster", timing.answer().direction());
        assertNull(timing.answer().speed());
        row(true, 3, 800, 1090, 1390);
        assertEquals(new BeaconTiming.Answer(3, "measured", ""), timing.answer());
        var copy = new BeaconTiming();
        copy.restore("junk," + timing.saved());
        assertEquals(timing.saved(), copy.saved());
        copy.update(true, 3, 0, false, 1);
        for (int i = 0; i < 4; i++) copy.update(false, i, i * 800, false, 1);
        assertEquals("timing", copy.answer().confidence());
    }

    @Test
    void rollingSixIgnoreOutliersLongGapsAndPause() {
        row(true, 1, 0, 100, 1100, 1600, 2100, 2700, 3200, 3600, 4100);
        assertEquals("1=500.0", timing.saved());
        timing.update(true, 10, 12000, false, 1);
        timing.update(true, 11, 12100, true, 1);
        timing.update(true, 12, 13100, false, 1);
        assertEquals("1=500.0", timing.saved());
        row(false, 1, 0, 100, 640, 1180);
        assertEquals("same", timing.answer().direction());
    }
}
