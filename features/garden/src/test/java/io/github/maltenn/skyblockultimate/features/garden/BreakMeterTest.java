package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BreakMeterTest {
    private final BreakMeter meter = new BreakMeter();

    private void hit(long at) {
        assertTrue(meter.add("Melon", at, 70, 0, at));
    }

    @Test
    void instantBreaksAndDecay() {
        for (int i = 0; i < 20; i++) hit(i * 50);
        assertTrue(meter.runBps().isEmpty()); // 19 intervals = 950 ms
        assertTrue(meter.current(950, 5000).isEmpty());
        for (int i = 20; i <= 40; i++) hit(i * 50);
        assertEquals(20, meter.runBps().orElseThrow()); // 40 intervals / 2 seconds
        assertEquals(100, meter.capPercent());
        assertEquals(20, meter.current(2000, 5000).orElseThrow());
        assertEquals(4, meter.current(6000, 5000).orElseThrow()); // 20 in (1000,6000]
        assertEquals(0, meter.current(7000, 5000).orElseThrow());
        assertFalse(meter.expired(6999, 5000));
        assertTrue(meter.expired(7000, 5000));
        assertEquals(41, meter.endRun().orElseThrow().blocks());
        hit(7100);
        assertEquals(1, meter.runBlocks());
        assertTrue(meter.endRun().isEmpty());
    }

    @Test
    void slowerLane() {
        for (int i = 0; i < 200; i++) hit(i * 60);
        assertEquals(199 / 11.94, meter.runBps().orElseThrow(), .001);
        assertEquals(39, meter.missed()); // round(20 * 11.94 - 200)
    }

    @Test
    void fastestFullWindowSurvivesRunAndDequeRollover() {
        for (int i = 0; i < 100; i++) hit(i * 100);
        assertTrue(meter.peak().isEmpty());
        for (int i = 0; i < 200; i++) hit(10000 + i * 50);
        for (int i = 0; i < 4700; i++) hit(20000 + i * 100);
        assertEquals(5000, meter.runBlocks());
        assertEquals(10, meter.current(489900, 5000).orElseThrow());
        assertEquals(20, meter.peak().orElseThrow()); // 200 fast hits in 10 s
        assertFalse(meter.overCap());
        meter.endRun();
        assertEquals(20, meter.peak().orElseThrow());
    }

    @Test
    void firstWindowCanWinEvenWhenItsEndFallsInAPause() {
        for (int i = 0; i < 100; i++) hit(i * 100);
        hit(12000);
        assertEquals(9.9, meter.peak().orElseThrow()); // 99 hits in (0,10000]
    }

    @Test
    void nonConsecutiveGhostMixedLaneAndImpossibleSpeed() {
        hit(0);
        meter.add("Pumpkin", 1, 70, 0, 100);
        assertFalse(meter.add("Melon", 0, 70, 0, 500));
        assertEquals(1, meter.ghosts());
        assertTrue(meter.add("Melon", 0, 70, 0, 1700));
        assertEquals("Melon", meter.runCrop());
        assertEquals(2.0 / 3, meter.runPurity());
        for (int i = 0; i < 21; i++) hit(2000 + i);
        assertTrue(meter.overCap());
    }

    @Test
    void oneCactusHitTakesTheColumnAboveInAnyOrder() {
        assertTrue(meter.add("Cactus", 5, 71, 0, 0, true));
        assertFalse(meter.add("Cactus", 5, 72, 0, 0, true));
        assertFalse(meter.add("Cactus", 5, 73, 0, 50, true));
        assertTrue(meter.add("Cactus", 6, 72, 0, 100, true));
        assertFalse(meter.add("Cactus", 6, 71, 0, 100, true));
        assertTrue(meter.add("Cactus", 5, 72, 0, 5000, true));
        assertEquals(3, meter.runBlocks());
        assertEquals(0, meter.ghosts());
        assertTrue(meter.add("Melon", 9, 70, 0, 5100));
        assertTrue(meter.add("Melon", 9, 71, 0, 5100)); // only cactus falls
    }

    @Test
    void lagMayBunchServerUpdatesButNotForThreeSeconds() {
        for (int i = 0; i < 40; i++) meter.add("Cactus", i, 70, 0, 1000 + i / 10 * 500, true);
        assertFalse(meter.overCap());
        for (int i = 40; i < 110; i++) meter.add("Cactus", i, 70, 0, 3000 + i, true);
        assertTrue(meter.overCap());
    }
}
