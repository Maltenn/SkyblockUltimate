package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AshfangFightTest {
    private final AshfangFight fight = new AshfangFight(new AshfangFight.Stats());
    private final AshfangScan scan = new AshfangScan();
    private static final Vec3 ZERO = new Vec3(0, 0, 0);

    private Mob mob(int id, String name, long hp) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.of(50_000_000),
                true, Optional.empty(), false, List.of(), ZERO, Optional.empty());
    }

    private AshfangFight.Changes read(long now, long hp, int blaze, int soul) {
        var mobs = new ArrayList<Mob>();
        mobs.add(mob(1, "Ashfang", hp));
        if (blaze > 0) mobs.add(mob(blaze, "Ashfang Follower", 10_000_000));
        List<HeadStand> heads = soul < 0 ? List.of() : List.of(
                new HeadStand(4, Optional.empty(), "a", ZERO.add(soul, 0, 0), OptionalLong.empty()));
        return fight.read(scan.read(mobs, heads, ZERO, now, Set.of("a"), Set.of()), now, 4, false);
    }

    @Test
    void healthAndLost() {
        assertFalse(read(0, 50_000_000, 0, -1).started());
        assertTrue(read(10, 49_000_000, 0, -1).started());
        fight.tick(20_009);
        assertTrue(fight.active());
        fight.tick(20_010);
        assertEquals(AshfangFight.State.LOST, fight.state);
        assertFalse(fight.kill(20_011));
    }

    @Test
    void recallGuardAndExpiry() {
        assertTrue(read(0, 50_000_000, 2, -1).started());
        read(9999, 50_000_000, 3, -1);
        assertEquals(36_101, fight.recall(9999));
        read(10_000, 50_000_000, 4, -1);
        read(40_000, 50_000_000, 4, -1);
        assertEquals(1, fight.recall(56_099));
        assertTrue(fight.due(56_100));
        assertFalse(fight.due(56_101));
        assertEquals(0, fight.recall(59_099));
        assertEquals(-1, fight.recall(59_100));
    }

    @Test
    void seenAtPredictionRearmsAndEarlyPullCorrects() {
        read(0, 50_000_000, 2, -1);
        assertEquals(0, fight.recall(46_100));
        assertTrue(read(46_100, 50_000_000, 0, -1).seenRecall());
        assertEquals(46_100, fight.recall(46_100));
        read(47_000, 50_000_000, 3, -1);
        assertTrue(read(91_000, 50_000_000, 0, -1).seenRecall());
        assertEquals(46_100, fight.recall(91_000));
    }

    @Test
    void freezeKillAndStore() {
        assertTrue(fight.freeze(0));
        assertEquals(1, fight.frozen(2999));
        assertEquals(0, fight.frozen(3000));
        assertTrue(fight.kill(8000));
        assertFalse(fight.kill(8001));
        assertTrue(fight.recent(15_999));
        assertFalse(fight.recent(16_000));
        fight.freeze(20_000);
        assertTrue(fight.kill(24_000));
        var stats = AshfangFight.Stats.decode(fight.stats.encode());
        assertEquals(2, stats.kills);
        assertEquals(4000, stats.bestMs);
        assertEquals(6000, stats.averageMs());
        assertEquals(0, AshfangFight.Stats.decode("v1,3,bad,0,0").kills);
    }

    @Test
    void joiningARunningFightNeverSetsABestTime() {
        assertTrue(read(0, 5_000_000, 0, -1).started());
        assertTrue(fight.kill(3000));
        assertEquals(1, fight.stats.kills);
        fight.freeze(20_000, true);
        assertTrue(fight.kill(22_000));
        fight.freeze(40_000);
        assertTrue(fight.kill(70_000));
        var stats = AshfangFight.Stats.decode(fight.stats.encode());
        assertEquals(3, stats.kills);
        assertEquals(30_000, stats.bestMs);
        assertEquals(30_000, stats.averageMs());
        assertEquals(2, AshfangFight.Stats.decode("v1,2,4000,12000,1").timed);
    }

    @Test
    void deliveriesNeedProximityAndSameOrNextDamageStep() {
        read(0, 48_000_000, 0, 4);
        assertTrue(read(100, 46_000_000, 0, -1).delivered());
        read(200, 46_000_000, 0, 1);
        read(300, 46_000_000, 0, -1);
        assertTrue(read(400, 43_500_000, 0, -1).delivered());
        read(500, 43_500_000, 0, 10);
        assertFalse(read(600, 41_500_000, 0, -1).delivered());
        read(700, 41_500_000, 0, 1);
        read(800, 41_500_000, 0, -1);
        read(900, 41_500_000, 0, -1);
        assertFalse(read(1000, 39_500_000, 0, -1).delivered());
        assertEquals(2, AshfangFight.Stats.decode(fight.stats.encode()).souls);
    }
}
