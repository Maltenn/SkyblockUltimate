package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BroodStage.*;
import static io.github.maltenn.skyblockultimate.features.combat.BroodCycle.Source.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class BroodCycleTest {
    private final BroodTimes times = new BroodTimes();
    private final BroodCycle cycle = new BroodCycle(times);
    private final Instant now = Instant.EPOCH;

    @Test
    void changes() {
        assertFalse(cycle.stage(SLAIN, TAB, now).exact());
        assertTrue(cycle.stage(DORMANT, TAB, now.plusSeconds(10)).exact());
        assertNull(cycle.stage(null, TAB, now.plusSeconds(15)));
        assertTrue(cycle.stage(SOON, TAB, now.plusSeconds(20)).exact());
        assertEquals("dormant=10", times.encode());
        assertFalse(cycle.stage(ALIVE, TAB, now.plusSeconds(30)).exact());
        assertNull(cycle.stage(IMMINENT, TAB, now.plusSeconds(40)));
        assertFalse(cycle.stage(IMMINENT, TAB, now.plusSeconds(41)).exact());
        assertFalse(cycle.stage(ALIVE, MOB, now.plusSeconds(50)).exact());
    }

    @Test
    void sameAsBossClockUntilLearned() {
        for (var stage : List.of(SLAIN, DORMANT, SOON, AWAKENING, IMMINENT)) {
            for (boolean exact : List.of(true, false)) {
                cycle.server("", now);
                if (exact) cycle.stage(BroodStage.values()[(stage.ordinal() + 5) % 6], TAB, now);
                cycle.stage(stage, TAB, now);
                assertEquals(exact, cycle.reading().exact());
                var clock = new BossClock();
                clock.brood(stage.id(), now, 30);
                for (long age : List.of(0L, 12L, 180L)) {
                    var when = now.plusSeconds(age);
                    var expected = clock.window(when);
                    assertEquals(new BroodCycle.Window(expected.earliest(), expected.latest(), false),
                            cycle.window(when).orElseThrow());
                }
            }
        }
    }

    @Test
    void sumAndLateJoin() {
        for (var stage : List.of(AWAKENING, IMMINENT)) {
            times.record(stage, 20);
            times.record(stage, 22);
        }
        cycle.stage(AWAKENING, SIDEBAR, now);
        assertEquals(new BroodCycle.Window(17, 50, false), cycle.window(now.plusSeconds(6)).orElseThrow());
        cycle.server("", now);
        cycle.stage(SOON, TAB, now);
        cycle.stage(AWAKENING, TAB, now);
        assertEquals(new BroodCycle.Window(28, 44, true), cycle.window(now.plusSeconds(6)).orElseThrow());
    }

    @Test
    void visitsAndRestart() {
        cycle.server("A", now);
        cycle.stage(DORMANT, TAB, now);
        cycle.stage(SOON, TAB, now);
        cycle.server("B", now);
        assertNull(cycle.reading());
        cycle.server("A", now.plusSeconds(5));
        assertEquals(RESTORED, cycle.reading().source());
        assertEquals(85, cycle.window(now.plusSeconds(5)).orElseThrow().latest());
        var copy = new BroodCycle(times);
        copy.restore(cycle.save(now.plusSeconds(5)), now.plusSeconds(10));
        copy.server("A", now.plusSeconds(10));
        assertTrue(copy.reading().exact());
        assertNull(copy.stage(SOON, TAB, now.plusSeconds(10)));
        assertEquals(TAB, copy.reading().source());
        assertEquals(now, copy.reading().since());
        copy.server("", now.plusSeconds(10));
        copy.stage(ALIVE, TAB, now.plusSeconds(10));
        copy.server("", now.plusSeconds(11));
        assertNull(copy.reading());
        copy.server("A", now.plusSeconds(960));
        assertNull(copy.reading());
    }

    @Test
    void eightServers() {
        for (int i = 0; i < 9; i++) {
            cycle.server("m" + i, now);
            cycle.stage(SOON, TAB, now);
        }
        cycle.server("m0", now);
        assertNull(cycle.reading());
        cycle.server("m1", now);
        assertNotNull(cycle.reading());
    }
}
