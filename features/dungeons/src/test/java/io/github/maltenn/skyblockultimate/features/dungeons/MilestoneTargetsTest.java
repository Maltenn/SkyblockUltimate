package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.MilestoneTargets.next;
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
    void gaps() {
        for (var cls : List.of(TANK, HEALER)) {
            assertTrue(next("M1", cls, 1).isEmpty());
            assertTrue(next("F7", cls, 3).isEmpty());
        }
        for (var cls : DungeonClass.values()) for (int step : List.of(4, 5, 6, 7, 9))
            assertTrue(next("F7", cls, step).isEmpty());
        assertTrue(next("E", MAGE, 0).isEmpty());
        assertTrue(next("F1", null, 0).isEmpty());
    }
}
