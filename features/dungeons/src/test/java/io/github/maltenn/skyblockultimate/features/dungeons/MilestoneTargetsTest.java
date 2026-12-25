package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.MilestoneTargets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MilestoneTargetsTest {
    private void row(String floor, DungeonClass cls, long... expected) {
        int i = 0;
        for (int step : List.of(0, 1, 2, 8)) assertEquals(expected[i++], next(floor, cls, step).orElseThrow());
    }

    @Test
    void wiki() {
        for (var cls : List.of(ARCHER, MAGE, BERSERK)) {
            row("F1", cls, 60000, 300000, 1200000, 18000000);
            row("F7", cls, 750000, 3750000, 15000000, 225000000);
            row("M1", cls, 850000, 4250000, 17000000, 255000000);
            assertEquals(1450000, next("M7", cls, 0).orElseThrow());
            assertEquals(3000000, next("F1", cls, 3).orElseThrow());
        }
        assertEquals(2000000, next("F2", MAGE, 2).orElseThrow());
        row("F1", TANK, 36000, 180000, 720000, 10800000);
        row("F7", TANK, 450000, 2250000, 9000000, 135000000);
        row("F1", HEALER, 300, 1200, 4800, 36000);
        row("F7", HEALER, 3750, 15000, 60000, 450000);
    }

    @Test
    void masterTankAndHealer() {
        int i = 0;
        for (long second : List.of(17_000L, 19_000L, 21_000L, 23_000L, 25_000L, 27_000L, 29_000L)) {
            String floor = "M" + ++i;
            assertEquals(second, next(floor, HEALER, 1).orElseThrow());
            assertEquals(4 * second, next(floor, HEALER, 2).orElseThrow());
        }
        assertEquals(2_550_000, next("M1", TANK, 1).orElseThrow());
        assertEquals(12_600_000, next("M3", TANK, 2).orElseThrow());
        assertEquals(17_400_000, next("M7", TANK, 2).orElseThrow());
        assertTrue(estimated("M3", HEALER) && estimated("M3", TANK));
        assertFalse(estimated("M3", MAGE) || estimated("F3", HEALER) || estimated(null, HEALER));
        assertEquals("~68k", MilestoneCard.goal(68_000, true));
    }

    @Test
    void gaps() {
        for (var cls : List.of(TANK, HEALER)) {
            for (int step : List.of(0, 3, 8)) assertTrue(next("M1", cls, step).isEmpty());
            assertTrue(next("F7", cls, 3).isEmpty());
        }
        for (var cls : DungeonClass.values()) for (int step : List.of(4, 5, 6, 7, 9))
            assertTrue(next("F7", cls, step).isEmpty());
        assertTrue(next("E", MAGE, 0).isEmpty());
        assertTrue(next("F1", null, 0).isEmpty());
    }
}
