package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WaterSimTest {
    static WaterBoard column() {
        var b = new WaterBoard();
        for (int i = ENTRY; i >= 0; i -= WIDTH) b.cells[i] = OPEN;
        System.arraycopy(new int[]{1,4,9,14,17}, 0, b.outlets, 0, 5);
        b.closed = 4;
        return b;
    }

    @Test void fallAndSingleToggle() {
        var sim = new WaterSim(column(), 0);
        sim.startWater();
        int arrival = 20 * WaterSim.FALL_TICKS;
        sim.run(arrival - 1);
        assertFalse(sim.wet().get(9));
        sim.step();
        sim.run(200);
        assertEquals(List.of(new WaterSim.Gate(2, arrival)), sim.gateEvents());
        assertEquals(0, sim.closed);
        assertTrue(sim.settled());
        sim.stopWater();
        sim.run(400);
        assertTrue(sim.wet().isEmpty());
    }

    @Test void landingAndLimits() {
        for (int drop : new int[]{3,6,0}) {
            var b = new WaterBoard();
            Arrays.fill(b.cells, ENTRY - 9, ENTRY + 10, OPEN);
            if (drop != 0) b.cells[ENTRY - WIDTH - drop] = OPEN;
            var sim = new WaterSim(b, 0);
            sim.startWater();
            sim.run(100);
            assertEquals(drop == 3, sim.wet().get(ENTRY - WIDTH - drop));
            assertEquals(drop != 3, sim.wet().get(ENTRY + 7));
            assertFalse(sim.wet().get(ENTRY + 8));
            assertFalse(sim.wet().get(ENTRY - 8));
        }
    }

    @Test void existingWaterContinuesThenDrainsInLayers() {
        var b = column();
        b.cells[ENTRY - WIDTH] = 0;
        b.wet.set(ENTRY);
        b.wet.set(ENTRY - WIDTH);
        var sim = new WaterSim(b, 10);
        sim.run(10 + 2 * WaterSim.FALL_TICKS);
        assertTrue(sim.wet().get(ENTRY - WIDTH * 3));
        sim.flip(0);
        assertFalse(sim.wet().get(ENTRY - WIDTH));
        sim.run(sim.tick + WaterSim.DRAIN_TICKS);
        assertFalse(sim.wet().get(ENTRY - WIDTH * 2));
        assertTrue(sim.wet().get(ENTRY - WIDTH * 3));
        sim.run(sim.tick + WaterSim.DRAIN_TICKS);
        assertFalse(sim.wet().get(ENTRY - WIDTH * 3));
    }
}
