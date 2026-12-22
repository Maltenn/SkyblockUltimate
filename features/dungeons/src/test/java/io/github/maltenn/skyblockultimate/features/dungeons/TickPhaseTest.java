package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TickPhase.Edge.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TickPhase.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.TickPhase.Change;
import java.util.List;
import org.junit.jupiter.api.Test;

class TickPhaseTest {
    private final TickPhase phase = new TickPhase();

    @Test
    void stormSkipsAndCorrections() {
        phase.start(STORM, 200, true);
        assertTrue(phase.estimated());
        assertTrue(phase.update(10).isEmpty());
        assertEquals(.5, phase.progress());
        assertEquals(10, phase.ticksToNext());
        assertEquals(List.of(new Change(CYCLE, 1)), phase.update(20));
        assertTrue(phase.update(20).isEmpty());
        assertEquals(List.of(new Change(CYCLE, 4)), phase.update(81));
        assertTrue(phase.update(60).isEmpty());
        assertTrue(phase.update(80, 4500).isEmpty());
        assertEquals(new TickPhase.Summary(STORM, 80, 4500, 500), phase.end());
        assertEquals(IDLE, phase.kind());
    }

    @Test
    void goldorKeepsOvershootAndWarnsOnce() {
        phase.configure(20, 100, 60, 60, 0);
        phase.start(GOLDOR_START, 1000, false);
        assertTrue(phase.update(99).isEmpty());
        assertEquals(List.of(new Change(COUNTDOWN_DONE, 0)), phase.update(104));
        assertEquals(GOLDOR, phase.kind());
        assertEquals(56, phase.ticksToNext());
        assertTrue(phase.estimated(), "no greeting seen yet");
        assertTrue(phase.update(150).isEmpty());
        phase.configure(20, 100, 60, 10, 10);
        assertEquals(List.of(new Change(WARN, 1)), phase.update(150));
        assertTrue(phase.update(151).isEmpty());
        assertEquals(List.of(new Change(CYCLE, 1)), phase.update(160));
        assertTrue(phase.update(155).isEmpty());
        assertTrue(phase.update(160).isEmpty());
        assertEquals(List.of(new Change(WARN, 2)), phase.update(210));
        assertEquals(1, phase.cycles());
    }

    @Test
    void goldorCycleRunsFromHisGreeting() {
        phase.start(GOLDOR_START, 1000, false);
        assertTrue(phase.update(50).isEmpty());
        phase.greet(50);
        assertEquals(14, phase.ticksToNext(), "the countdown goes on");
        assertEquals(List.of(new Change(COUNTDOWN_DONE, 0)), phase.update(64));
        assertFalse(phase.estimated());
        assertEquals(46, phase.ticksToNext());
        phase.greet(70);
        assertEquals(List.of(new Change(CYCLE, 1)), phase.update(110), "a repeat changes nothing");
        assertEquals(46, phase.summary().ticks(), "lag still counts from the end of the countdown");

        phase.start(GOLDOR_START, 1000, false);
        phase.update(64);
        phase.update(130);
        assertEquals(1, phase.cycles());
        phase.greet(130);
        assertFalse(phase.estimated());
        assertEquals(0, phase.cycles());
        assertTrue(phase.update(189).isEmpty());
        assertEquals(List.of(new Change(CYCLE, 1)), phase.update(190));
    }

    @Test
    void necronCompletesOnceEvenWithZeroDelay() {
        phase.start(NECRON_START, 10, true);
        phase.configure(10, 20, 30, 0, 0);
        assertEquals(List.of(new Change(COUNTDOWN_DONE, 0)), phase.update(0));
        assertTrue(phase.update(100).isEmpty());
        assertEquals(1, phase.progress());
        phase.end();
        assertEquals(DONE, phase.kind());
    }
}
