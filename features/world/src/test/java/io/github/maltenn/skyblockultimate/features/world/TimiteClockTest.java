package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

class TimiteClockTest {
    private final Vec3 p = new Vec3(0, 0, 0);
    private final TimiteClock clock = new TimiteClock();

    private void hold(String block, int start, int ms) {
        for (int i = 0; i < ms; i += 200) clock.use(new BlockUsed(block, p, start + i));
    }

    @Test
    void continuity() {
        hold(YOUNG_BLOCK, 0, 800);
        clock.tick(1000);
        assertEquals(10, clock.left(1000, Ore.TIMITE));
        clock.tick(1050);
        assertNull(clock.position());
        clock.use(new BlockUsed(YOUNG_BLOCK, p, 1200));
        clock.use(new BlockUsed(YOUNG_BLOCK, p.add(1, 0, 0), 1400));
        assertEquals(20, clock.left(1400, Ore.TIMITE));
        clock.end();
        assertNull(clock.position());
    }

    @Test
    void slidingMedianAndStorage() {
        for (int ms : new int[]{2100, 1800, 1900, 300, 9000}) {
            clock.end();
            hold(YOUNG_BLOCK, 0, ms);
            clock.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p, ms));
        }
        assertEquals("young=1900,3;timite=1800,0;expire=31000,0", clock.encode());
        assertEquals(clock.encode(), TimiteClock.parse(clock.encode()).encode());
        for (int i = 0; i < 9; i++) clock.expired(30000 + i * 100);
        clock.expired(5000);
        clock.expired(61000);
        assertEquals(30400, clock.expiry());
        clock.expired(31000);
        assertEquals(30500, clock.expiry());
        clock.forget();
        assertEquals(clock.encode(), TimiteClock.parse("young=1950,4;timite=oops;expire=30000,5").encode());
        assertEquals(31000, clock.expiry());
        assertEquals(0, clock.learned(Ore.YOUNGITE));
    }

    @Test
    void followBothStages() {
        assertEquals(Ore.TIMITE, TimiteClock.target("auto", chrono(new InventorySnapshot(Map.of()))));
        assertEquals(Ore.OBSOLITE, TimiteClock.target("auto", chrono(new InventorySnapshot(
                Map.of(25, TimiteSignalsTest.item("CHRONO_PICKAXE"))))));
        assertEquals(Ore.TIMITE, TimiteClock.target("timite", true));
        assertEquals(Ore.OBSOLITE, TimiteClock.target("obsolite", false));
        hold(YOUNG_BLOCK, 0, 1900);
        clock.change(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p, 1900));
        assertEquals("Stop · Timite", clock.cue(Ore.TIMITE, 0));
        assertEquals(18, clock.left(1900, Ore.OBSOLITE));
        hold(TIMITE_BLOCK, 2000, 1600);
        assertEquals(1700, clock.change(new BlockChanged(TIMITE_BLOCK, OBSOLITE_BLOCK, p, 3600)).ms());
        assertEquals("Obsolite · needs Chrono Pickaxe", clock.cue(Ore.TIMITE, 0));
        assertEquals("Stop · Obsolite", clock.cue(Ore.OBSOLITE, 0));
    }
}
