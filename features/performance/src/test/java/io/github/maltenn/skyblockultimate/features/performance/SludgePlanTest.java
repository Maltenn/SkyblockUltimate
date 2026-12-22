package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SludgePlanTest {
    private static final Vec3 FEET = new Vec3(0, 0, 0);
    private static final SludgePlan.Rules RULES = new SludgePlan.Rules(10, 12, 3, 5);
    private final SludgePlan plan = new SludgePlan();

    private static Mob mob(int id, double z) {
        return mob(id, z, "Sludge", 5000, 5000, true);
    }

    private static Mob mob(int id, double z, String name, long hp, long max, boolean body) {
        Vec3 pos = new Vec3(0, 0, z);
        return new Mob(id, name, OptionalInt.empty(), hp < 0 ? OptionalLong.empty() : OptionalLong.of(hp),
                max < 0 ? OptionalLong.empty() : OptionalLong.of(max), false, Optional.empty(), false,
                List.of(name), pos, body ? Optional.of(Box.around(pos, 1, 3.24)) : Optional.empty());
    }

    private static List<Mob> crowd(int n) {
        return IntStream.range(0, n).mapToObj(i -> mob(i, 17 + i)).toList();
    }

    private SludgePlan.Result read(long now, List<Mob> mobs) {
        return plan.read(mobs, List.of(), FEET, Optional.empty(), now, RULES);
    }

    @Test
    void continuousEntryAndStrictExit() {
        assertFalse(read(0, crowd(11)).active());
        assertFalse(read(900, crowd(9)).active());
        assertFalse(read(1000, crowd(10)).active());
        assertFalse(read(1999, crowd(10)).active());
        assertTrue(read(2000, crowd(11)).active());
        assertTrue(read(2100, crowd(6)).active());
        assertTrue(read(7100, crowd(7)).active());
        assertTrue(read(7200, crowd(6)).active());
        assertTrue(read(12199, crowd(6)).active());
        assertFalse(read(12200, crowd(6)).active());
    }

    @Test
    void nearestAndAimFromEyes() {
        var mobs = crowd(10);
        read(0, mobs);
        assertEquals(Set.of(3, 4, 5, 6, 7, 8, 9), read(1000, mobs).ids());
        assertEquals(0, plan.read(mobs, List.of(), FEET, Optional.of(new Look(9, 0)), 1100, RULES).hidden());
        assertEquals(7, plan.read(mobs, List.of(), FEET, Optional.of(new Look(11, 0)), 1200, RULES).hidden());
    }

    private boolean hidden(long time, double distance) {
        List<Mob> mobs = new ArrayList<>(crowd(9));
        mobs.add(mob(99, distance));
        mobs.sort(Comparator.comparingDouble(m -> m.position().z()));
        return read(time, mobs).ids().contains(99);
    }

    @Test
    void radiusHasTwoBlockMarginOnLeaving() {
        hidden(0, 22);
        assertTrue(hidden(1000, 22));
        // Three closer bodies ensure that nearest-N cannot mask the radius test.
        var mobs = new ArrayList<>(crowd(10));
        for (int i = 0; i < 3; i++) mobs.set(i, mob(i, i + 1));
        mobs.set(3, mob(99, 12));
        assertFalse(read(3000, mobs).ids().contains(99));
        mobs.set(3, mob(99, 13.99));
        assertFalse(read(3200, mobs).ids().contains(99));
        mobs.set(3, mob(99, 14));
        assertTrue(read(3400, mobs).ids().contains(99));
    }

    @Test
    void approachAccumulatesAndGoneIdsLoseHistory() {
        hidden(0, 32);
        assertTrue(hidden(1000, 32));
        assertTrue(hidden(1500, 31));
        assertFalse(hidden(2000, 30.9));
        assertFalse(hidden(4999, 30.9));
        assertTrue(hidden(5000, 30.9));
        assertFalse(hidden(5200, 28));
        read(5400, crowd(10));
        assertTrue(hidden(5600, 28));
    }

    @Test
    void exactNameBodyAndHealthRequired() {
        var mobs = new ArrayList<>(crowd(10));
        for (String name : List.of("Bayou Sludge", "Corrupted Sludge", "Yog", "", "Sludge Juice")) {
            mobs.add(mob(mobs.size(), 30, name, 1, 1, true));
        }
        mobs.add(mob(15, 30, "Sludge", 1, 2, true));
        mobs.add(mob(16, 30, "Sludge", -1, 2, true));
        mobs.add(mob(17, 30, "Sludge", 2, -1, true));
        mobs.add(mob(18, 30, "Sludge", 2, 2, false));
        mobs.add(mob(19, 30, "sLuDgE", 2, 2, true));
        read(0, mobs);
        var result = read(1000, mobs);
        assertEquals(14, result.near());
        assertEquals(Set.of(3, 4, 5, 6, 7, 8, 9, 19), result.ids());
    }

    @Test
    void drawnClaimWinsAndOnlyMatchingNearbyLinesGo() {
        var mobs = crowd(10);
        read(0, mobs);
        var tags = List.of(new NameTag(100, "Sludge", new Vec3(0, 2, 20)),
                new NameTag(101, "Sludge", new Vec3(1.5, 4, 25)),
                new NameTag(102, "Sludge", new Vec3(1.51, 4, 25)),
                new NameTag(103, "Sludge", new Vec3(0, 4.1, 25)),
                new NameTag(104, "Sludge", new Vec3(0, -0.1, 25)),
                new NameTag(105, "Other", new Vec3(0, 2, 25)));
        var result = plan.read(mobs, tags, FEET, Optional.empty(), 1000, RULES);
        assertEquals(Set.of(3, 4, 5, 6, 7, 8, 9, 101), result.ids());
        assertEquals(7, result.hidden());
    }

    @Test
    void randomCrowdsNeverHideInsideRadius() {
        Random random = new Random(994);
        read(0, crowd(10));
        for (int i = 0; i < 100; i++) {
            var mobs = IntStream.range(0, 80).mapToObj(id -> mob(id, random.nextDouble(48)))
                    .sorted(Comparator.comparingDouble(m -> m.position().z())).toList();
            var ids = read(1000 + i * 200, mobs).ids();
            for (Mob mob : mobs) if (mob.position().distanceTo(FEET) <= 12) assertFalse(ids.contains(mob.id()));
        }
    }
}
