package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class FlowStreakTest {
    private final FlowStreak run = new FlowStreak();
    private final Vec3 origin = new Vec3(0, 0, 0);
    private final Vec3 edge = new Vec3(-3, 3, 3);

    @Test
    void ghostAndExactExpiry() {
        assertTrue(run.own(origin, "Stone", 0));
        assertFalse(run.own(origin, "Stone", 999));
        assertEquals(91, run.tenths(999));
        assertTrue(run.own(origin, "Stone", 1000));
        assertEquals(100, run.tenths(1000));
        assertTrue(run.expire(10999).isEmpty());
        assertEquals(new FlowStreak.Ended(2, 11, false), run.expire(11000).orElseThrow());
        assertTrue(run.expire(11001).isEmpty());
        run.own(origin, "Stone", 12000);
        run.own(origin, "Stone", 22000);
        assertEquals(1, run.blocks(22000));
        assertEquals(10, run.expire(33000).orElseThrow().seconds());
    }

    @Test
    void spreadRequiresNearbyDirectHitAndNeverRefreshes() {
        assertFalse(run.spread(edge, "Ore", 0));
        run.own(origin, "Ore", 300);
        assertFalse(run.spread(origin, "Ore", 301));
        assertFalse(run.spread(edge, "Stone", 302));
        assertFalse(run.spread(new Vec3(0, 4, 0), "Ore", 303));
        assertTrue(run.spread(edge, "Ore", 800));
        assertFalse(run.spread(new Vec3(1, 1, 1), "Ore", 801));
        assertFalse(run.own(edge, "Ore", 900));
        assertEquals(2, run.expire(10300).orElseThrow().blocks());
    }

    @Test
    void spreadJustBeforeTheBreakCountsOnce() {
        run.spread(edge, "Ore", 0);
        run.spread(new Vec3(1, 0, 0), "Stone", 100);
        run.spread(new Vec3(0, 4, 0), "Ore", 100);
        run.own(origin, "Ore", FlowStreak.BEFORE);
        assertEquals(2, run.blocks(FlowStreak.BEFORE));
        assertFalse(run.spread(edge, "Ore", 300));
        assertEquals(100, run.tenths(FlowStreak.BEFORE));
        run.own(new Vec3(0, 1, 0), "Ore", 1000);
        assertEquals(3, run.blocks(1000));
    }

    @Test
    void spreadCooldownAndMemoryLimit() {
        run.own(origin, "Ore", 0);
        assertTrue(run.spread(edge, "Ore", 0));
        run.own(origin, "Ore", 1800);
        assertFalse(run.spread(edge, "Ore", 1999));
        assertTrue(run.spread(edge, "Ore", 2000));
        for (int i = 1; i <= 300; i++) run.own(new Vec3(i, 0, 0), "Ore", 2000 + i);
        assertEquals(128, run.positions(2300));
    }

    @Test
    void bulkBoundsAndFirstCapTime() {
        assertFalse(run.bulk(0, 0));
        assertFalse(run.bulk(1001, 0));
        assertTrue(run.bulk(199, 0));
        assertEquals(-1, run.maxSeconds(0));
        assertTrue(run.bulk(1, 2000));
        assertTrue(run.bulk(1000, 5000));
        assertEquals(2, run.maxSeconds(5000));
        assertEquals(new FlowStreak.Ended(1200, 15, true), run.expire(15000).orElseThrow());
    }
}
