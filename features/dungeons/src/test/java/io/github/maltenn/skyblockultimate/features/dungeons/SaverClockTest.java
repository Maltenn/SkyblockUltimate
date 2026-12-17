package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Saver.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SaverClockTest {
    private final SaverClock clock = new SaverClock();

    @Test
    void independentWindowsAndOneReadyEdge() {
        clock.proc(SPIRIT, 10);
        assertEquals(3000, clock.invincibleLeft(SPIRIT, 10));
        assertEquals(0, clock.invincibleLeft(SPIRIT, 3010));
        assertEquals(30000, clock.cooldownLeft(SPIRIT, 10));
        assertEquals(0f, clock.fill(SPIRIT, 10));
        assertEquals(.5f, clock.fill(SPIRIT, 15010));
        assertTrue(clock.readyEdges(30009).isEmpty());
        assertTrue(clock.readyEdges(30010).contains(SPIRIT));
        assertEquals(1f, clock.fill(SPIRIT, 30010));
        assertTrue(clock.readyEdges(30011).isEmpty());
    }

    @Test
    void loreThenReductionThenCap() {
        clock.configure(BONZO, 200, 2.5);
        assertEquals(200000, clock.cooldownMillis(BONZO));
        clock.learnLore(BONZO, 120);
        clock.modifiers("hub", 25, true);
        assertEquals(120000, clock.cooldownMillis(BONZO));
        clock.modifiers("dungeon", 25, true);
        assertEquals(90000, clock.cooldownMillis(BONZO));
        clock.proc(BONZO, 0);
        assertEquals(2500, clock.invincibleLeft(BONZO, 0));
        assertTrue(clock.proc(BONZO, 73456));
        assertTrue(clock.learned(BONZO));
        assertEquals(73000, clock.cooldownMillis(BONZO));
        assertFalse(clock.proc(BONZO, 150000));
        assertEquals(73000, clock.cooldownLeft(BONZO, 150000));
        clock.modifiers("hub", 25, false);
        assertEquals(120000, clock.cooldownMillis(BONZO));
        clock.clear();
        clock.modifiers("hub", 0, true);
        assertEquals(200000, clock.cooldownMillis(BONZO));
        assertEquals(0, clock.procCount(BONZO));
        assertTrue(clock.ready(BONZO, 150000));
        assertFalse(clock.learned(BONZO));
    }

    @Test
    void lateProcAndUnknownInputs() {
        clock.proc(PHOENIX, 0);
        assertFalse(clock.proc(PHOENIX, 61000));
        assertFalse(clock.learned(PHOENIX));
        assertEquals(2, clock.procCount(PHOENIX));
        assertTrue(ofItem("UNKNOWN").isEmpty());
        assertTrue(ofItem(null).isEmpty());
        clock.learnLore(null, 10);
        assertFalse(clock.proc(null, 1));
        assertTrue(clock.ready(null, 1));
        assertEquals(1f, clock.fill(null, 1));
        assertEquals(0, clock.invincibleLeft(null, 1));
    }
}
