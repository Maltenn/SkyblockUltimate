package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HealingPoolsTest {
    private final HealingPools pools = new HealingPools();
    static final Vec3 ZERO = new Vec3(0, 0, 0);

    static ParticleSent cloud(Vec3 centre, int i, long time) {
        return packet(centre, i, time, 1.5, 1, 0, ZERO, true);
    }

    private static ParticleSent packet(Vec3 centre, int i, long time, double radius, int count,
                                       float speed, Vec3 spread, boolean far) {
        double angle = Math.TAU * i / 12;
        return new ParticleSent("minecraft:cloud", centre.add(radius * Math.cos(angle), 0, radius * Math.sin(angle)),
                spread, count, speed, far, time);
    }

    private int ring(double x, long time) {
        int hits = 0;
        for (int i = 0; i < 12; i++) if (pools.accept(cloud(ZERO.add(x, 0, 0), i, time)) != null) hits++;
        return hits;
    }

    @Test
    void refreshAndCylinder() {
        assertEquals(1, ring(0, 0));
        var pool = pools.live(999).getFirst();
        assertTrue(pool.inside(new Vec3(1.5, 1.5, 0)));
        assertFalse(pool.inside(new Vec3(1.51, 0, 0)));
        assertFalse(pool.inside(new Vec3(0, -1.51, 0)));
        assertEquals(0, ring(.4, 999));
        assertEquals(1, pools.live(1998).size());
        assertTrue(pools.live(1999).isEmpty());
    }

    @Test
    void tenDistinctEvenWhenLastHasNoOpposite() {
        for (int i = 0; i < 12; i++) pools.accept(cloud(ZERO, 0, 0));
        assertTrue(pools.live(0).isEmpty());
        for (int i = 1; i < 9; i++) pools.accept(cloud(ZERO, i, 0));
        assertTrue(pools.live(0).isEmpty());
        assertNotNull(pools.accept(cloud(ZERO, 9, 150)));
        pools.clear();
        for (int i = 0; i < 9; i++) pools.accept(cloud(ZERO, i, 0));
        pools.accept(cloud(ZERO, 9, 151));
        assertTrue(pools.live(151).isEmpty());
        pools.clear();
        for (int i = 1; i <= 10; i++) if (i != 6) pools.accept(cloud(ZERO, i, 0));
        assertNotNull(pools.accept(cloud(ZERO, 6, 0)));
    }

    @Test
    void mixedBurstsAndMissingSpeed() {
        for (int i = 0; i < 12; i++) {
            pools.accept(cloud(ZERO, i, 0));
            pools.accept(packet(ZERO.add(2, 0, 0), i, 0, 1.5, 1, Float.NaN, ZERO, true));
        }
        assertEquals(2, pools.live(0).size());
    }

    @Test
    void rejectsNoise() {
        for (int i = 0; i < 12; i++) {
            pools.accept(new ParticleSent("minecraft:flame", cloud(ZERO, i, 0).position(), ZERO, 1, 0, true, 0));
            pools.accept(packet(ZERO, i, 0, 1.4, 1, 0, ZERO, true));
            pools.accept(packet(ZERO, i, 0, 1.6, 1, 0, ZERO, true));
            pools.accept(cloud(ZERO.add(0, i % 2, 0), i, 0));
            pools.accept(packet(ZERO, i, 0, 1.5, 2, 0, ZERO, true));
            pools.accept(packet(ZERO, i, 0, 1.5, 1, .1f, ZERO, true));
            pools.accept(packet(ZERO, i, 0, 1.5, 1, 0, new Vec3(0, 0, .001), true));
            pools.accept(packet(ZERO, i, 0, 1.5, 1, 0, ZERO, false));
        }
        assertTrue(pools.live(0).isEmpty());
    }

    @Test
    void acceptsToleranceAndKeepsTheNinetySixthPacket() {
        pools.accept(cloud(ZERO, 0, 0));
        for (int i = 0; i < 86; i++) pools.accept(cloud(ZERO.add(30, 0, 0), 0, 0));
        for (int i = 1; i < 10; i++) {
            pools.accept(packet(ZERO, i, 150, 1.5, 1, .0001f, new Vec3(.0001, -.0001, .0001), true));
        }
        assertEquals(1, pools.live(150).size());
    }

    @Test
    void oldestPacketsAndPoolsEvicted() {
        pools.accept(cloud(ZERO, 0, 0));
        for (int i = 0; i < 87; i++) pools.accept(cloud(ZERO.add(30, 0, 0), 0, 0));
        for (int i = 1; i < 10; i++) pools.accept(cloud(ZERO, i, 0));
        assertTrue(pools.live(0).isEmpty());
        assertNotNull(pools.accept(cloud(ZERO, 10, 0)));
        for (int i = 1; i <= 6; i++) assertEquals(1, ring(i * 10, i));
        assertEquals(6, pools.live(6).size());
        assertEquals(10, pools.live(6).getFirst().centre.x(), .001);
    }
}
