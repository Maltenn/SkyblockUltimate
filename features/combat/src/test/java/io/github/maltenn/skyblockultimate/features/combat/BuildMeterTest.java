package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BuildMeterTest {
    private final BuildMeter meter = new BuildMeter();

    @Test
    void movingRate() {
        meter.accept(10, false, 0);
        assertTrue(meter.rate().isEmpty());
        meter.accept(12, false, 1000);
        assertTrue(meter.rate().isEmpty());
        meter.accept(14, false, 2000);
        assertEquals(2, meter.rate().orElseThrow());
        assertEquals(43, meter.eta(2000).orElseThrow());
        meter.accept(14, false, 13000);
        assertTrue(meter.rate().isEmpty());
        assertTrue(meter.eta(13000).isEmpty());
    }

    @Test
    void skippedStepsAndStunAreOncePerRun() {
        meter.accept(80, false, 0);
        for (int step : List.of(25, 50, 75)) assertTrue(meter.crossed(step));
        assertFalse(meter.crossed(100));
        assertTrue(meter.stunDue(60));
        meter.accept(100, false, 2000);
        assertTrue(meter.crossed(100));
        for (int step : List.of(25, 50, 75, 100)) assertFalse(meter.crossed(step));
        assertFalse(meter.stunDue(60));
        meter.reset();
        assertTrue(meter.rate().isEmpty());
        assertFalse(meter.crossed(25));
        meter.accept(60, false, 4000);
        assertTrue(meter.crossed(25));
        assertTrue(meter.stunDue(60));
        assertEquals(0, meter.drop());
    }

    @Test
    void newLowsAndRecovery() {
        meter.accept(70, false, 0);
        meter.accept(62, false, 100);
        assertEquals(8, meter.drop());
        assertEquals(0, meter.drop());
        meter.accept(62, false, 200);
        assertEquals(0, meter.drop());
        meter.accept(60, false, 300);
        assertEquals(10, meter.drop());
        meter.accept(65, false, 2500);
        meter.accept(57, false, 3000);
        assertEquals(8, meter.drop());
        meter.accept(20, true, 4000);
        assertEquals(0, meter.drop());
        assertTrue(meter.rate().isEmpty());
    }
}
