package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BroodStage.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BroodTimesTest {
    @Test
    void boundedAndPersistent() {
        var times = new BroodTimes();
        times.record(SOON, 4);
        times.record(SOON, 901);
        times.record(SOON, 5);
        assertFalse(times.learned(SOON));
        times.record(SOON, 900);
        assertEquals(new BroodTimes.Bounds(2, 903), times.bounds(SOON).orElseThrow());
        for (int i = 10; i < 20; i++) times.record(SOON, i);
        times.recordCycle(100);
        times.recordCycle(120);
        var copy = BroodTimes.decode(times.encode());
        assertEquals(110L, copy.cycle().orElseThrow());
        assertEquals(new BroodTimes.Bounds(7, 22), copy.bounds(SOON).orElseThrow());
        assertEquals("", BroodTimes.decode(times.encode() + ",bad").encode());
        copy.learn(false);
        copy.record(SOON, 55);
        copy.recordCycle(50);
        assertTrue(copy.bounds(SOON).isEmpty());
        assertEquals(times.encode(), copy.encode());
    }
}
