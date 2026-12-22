package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaterPlannerTest {
    private static WaterPlanner.Plan solve(WaterBoard b, int elapsed) {
        var search = new WaterPlanner(b, elapsed);
        while (!search.done()) assertTrue(search.slice(17) <= 17);
        assertTrue(search.nodes() <= WaterPlanner.BUDGET);
        var plan = search.result();
        assertNotNull(plan);
        var sim = new WaterSim(b, elapsed);
        for (var move : plan.moves()) {
            sim.run(move.tick());
            sim.flip(move.type());
        }
        sim.run(plan.finish() + 100);
        assertEquals(0, sim.closed);
        assertEquals(b.closed, sim.outlets);
        for (var event : sim.gateEvents()) assertNotEquals(0, b.closed & (1 << event.gate()));
        return plan;
    }

    @Test void preWaterAndWrongMidRunFlip() {
        var b = WaterSimTest.column();
        b.cells[ENTRY - 5 * WIDTH] = 0;
        b.extended = b.types = 1;
        assertEquals(2, solve(b, 0).moves().size());
        b.wet.set(ENTRY);
        b.wet.set(ENTRY - WIDTH);
        solve(b, 8);
    }

    private static WaterBoard fork() {
        var b = new WaterBoard();
        System.arraycopy(new int[]{1,6,9,12,17}, 0, b.outlets, 0, 5);
        int landing = ENTRY - 2 * WIDTH;
        b.cells[ENTRY] = b.cells[ENTRY - WIDTH] = OPEN;
        Arrays.fill(b.cells, landing - 3, landing + 4, OPEN);
        for (int i = landing; i >= 0; i -= WIDTH) b.cells[i - 3] = b.cells[i + 3] = OPEN;
        b.cells[landing + 1] = 0;
        b.types = 1;
        return b;
    }

    @Test void timedSplitAfterResidualWaterDrains() {
        var b = fork();
        b.closed = 10;
        b.extended = 1;
        b.wet.set(ENTRY);
        b.wet.set(WIDTH + 1);
        b.cells[WIDTH + 1] = OPEN;
        b.cells[1] = 0;
        // Opening the fork immediately would also release the pocket above purple.
        assertTrue(solve(b, 0).moves().getFirst().tick() > 0);
    }

    @Test void blockTheAlreadyOpenOutlet() {
        var b = fork();
        b.closed = 2;
        solve(b, 0);
    }

    @Test void threeClosedGatesAcrossTwoForks() {
        var b = fork();
        b.closed = 14;
        b.outlets[1] = 4;
        b.outlets[2] = 8;
        for (int row = 0; row < 10; row++) {
            b.cells[row * WIDTH + 6] = WALL;
            b.cells[row * WIDTH + 4] = b.cells[row * WIDTH + 8] = OPEN;
        }
        Arrays.fill(b.cells, 10 * WIDTH + 4, 10 * WIDTH + 9, OPEN);
        for (int type = 1; type < 6; type++) b.cells[type * WIDTH + 4] = type;
        b.types = 63;
        b.extended = 37;
        solve(b, 0);
    }

    @Test void impossibleWithinBudget() {
        var b = WaterSimTest.column();
        b.closed = 1;
        var search = new WaterPlanner(b, 0);
        while (!search.done()) search.slice(200);
        assertNull(search.result());
        assertTrue(search.nodes() <= WaterPlanner.BUDGET);
    }
}
