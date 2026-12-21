package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class SpreadMapMeterTest {
    private static final Vec3 AT = new Vec3(10, 20, 30);
    private final SpreadMapMeter meter = new SpreadMapMeter();

    @Test
    void inclusiveWindowAndRadiusWithoutOwnOrDuplicates() {
        meter.own(AT, 100);
        meter.changed(AT, 101);
        meter.changed(AT.add(1, 0, 0), 102);
        meter.changed(AT.add(1, 0, 0), 103);
        meter.changed(AT.add(0, 2, 0), 350);
        assertFalse(meter.expire(350));
        meter.changed(AT.add(0, 1, 0), 351);
        assertTrue(meter.expire(351));
        assertEquals(200, meter.hundredths());
        assertEquals(0, meter.faceOnly());
    }

    @Test
    void foreignBreakSpoilsWholeSampleOnlyInsideFive() {
        for (double distance : new double[]{2.01, 5, 5.01}) {
            meter.own(AT, 0);
            meter.changed(AT.add(1, 0, 0), 100);
            meter.changed(AT.add(distance, 0, 0), 250);
            meter.expire(251);
        }
        assertEquals(1, meter.size());
        assertEquals(1, meter.faceOnly());
        assertEquals(100, meter.hundredths());
    }

    @Test
    void overlappingBreaksKeepBothWindowsWithoutCountingOwnOrSharedBlocksTwice() {
        meter.own(AT, 0);
        meter.own(AT.add(2, 0, 0), 100);
        meter.changed(AT, 105);
        meter.changed(AT.add(2, 0, 0), 106);
        meter.changed(AT.add(1, 0, 0), 120);
        meter.changed(AT.add(-1, 0, 0), 250);
        meter.expire(251);
        assertEquals(100, meter.hundredths());
        meter.expire(351);
        assertEquals(2, meter.size());
        assertEquals(100, meter.hundredths());
    }

    @Test
    void evictsFirstOfFiftyOneIncludingItsFaceFlag() {
        for (int i = 0; i <= 50; i++) {
            meter.own(AT, i * 500);
            meter.changed(AT.add(1, 0, 0), i * 500);
            if (i == 0) meter.changed(AT.add(1, 1, 0), 1);
            meter.expire(i * 500 + 251);
            if (i == 49) assertEquals(102, meter.hundredths());
        }
        assertEquals(50, meter.size());
        assertEquals(50, meter.faceOnly());
        assertEquals(100, meter.hundredths());
    }
}
