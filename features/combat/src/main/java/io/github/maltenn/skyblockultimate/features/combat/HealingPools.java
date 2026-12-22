package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/** Opposite cloud packets give a centre even if the burst is incomplete or interleaved. */
final class HealingPools {
    static final String CLOUD = "minecraft:cloud";
    static final int LIMIT = 6;
    private static final int CAPACITY = 96;
    private final ParticleSent[] points = new ParticleSent[CAPACITY];
    private final BitSet[] opposites = new BitSet[CAPACITY];
    private final Vec3[] distinct = new Vec3[10];
    private int start, size;
    private final List<Pool> pools = new ArrayList<>(LIMIT);

    static final class Pool {
        final Vec3 centre;
        private long last;
        boolean entered;

        Pool(Vec3 centre, long now) {
            this.centre = centre;
            last = now;
        }

        boolean inside(Vec3 feet) {
            return Math.abs(feet.y() - centre.y()) <= 1.5 && horizontal(feet, centre) <= 1.5;
        }
    }

    List<Pool> live(long now) {
        for (int i = pools.size() - 1; i >= 0; i--) {
            if (now - pools.get(i).last >= 1000) pools.remove(i);
        }
        return pools;
    }

    void clear() {
        pools.clear();
        Arrays.fill(points, null);
        Arrays.fill(distinct, null);
        size = 0;
    }

    /** Returns only newly discovered pools. */
    Pool accept(ParticleSent packet) {
        Vec3 spread = packet.spread();
        if (!CLOUD.equals(packet.type()) || !packet.alwaysShow() || packet.count() != 1
                || !(Float.isNaN(packet.speed()) || zero(packet.speed()))
                || !zero(spread.x()) || !zero(spread.y()) || !zero(spread.z())) return null;
        long now = packet.atMillis();
        while (size == CAPACITY || size > 0 && now - points[start].atMillis() > 150) {
            start = (start + 1) % CAPACITY;
            size--;
        }
        int slot = (start + size) % CAPACITY;
        Vec3 point = packet.position();
        points[slot] = packet;
        if (opposites[slot] != null) opposites[slot].clear();
        for (int i = 0; i < size; i++) {
            int index = (start + i) % CAPACITY;
            Vec3 other = points[index].position();
            if (Math.abs(point.y() - other.y()) <= .01 && Math.abs(horizontal(point, other) - 3) <= .02) {
                if (opposites[slot] == null) opposites[slot] = new BitSet(CAPACITY);
                opposites[slot].set(index);
            }
        }
        size++;
        if (size < distinct.length) return null;

        // Try newest pairs first. A tenth point may have lost its own opposite.
        for (int i = size - 1; i > 0; i--) {
            int index = (start + i) % CAPACITY;
            BitSet pairs = opposites[index];
            if (pairs == null) continue;
            Vec3 a = points[index].position();
            for (int j = pairs.nextSetBit(0); j >= 0; j = pairs.nextSetBit(j + 1)) {
                if ((j - start + CAPACITY) % CAPACITY >= i) continue; // expired or overwritten
                Vec3 b = points[j].position();
                double x = (a.x() + b.x()) / 2, y = (a.y() + b.y()) / 2, z = (a.z() + b.z()) / 2;
                if (onRing(point, x, y, z) && confirmed(x, y, z)) return hit(x, y, z, now);
            }
        }
        return null;
    }

    private static boolean zero(double value) { return Math.abs(value) <= .0001; }

    private Pool hit(double x, double y, double z, long now) {
        live(now);
        for (int i = 0; i < pools.size(); i++) {
            Pool pool = pools.get(i);
            double dx = pool.centre.x() - x, dy = pool.centre.y() - y, dz = pool.centre.z() - z;
            if (dx * dx + dy * dy + dz * dz <= .25) {
                pool.last = now;
                return null;
            }
        }
        if (pools.size() == LIMIT) pools.removeFirst();
        Pool pool = new Pool(new Vec3(x, y, z), now);
        pools.add(pool);
        return pool;
    }

    private boolean confirmed(double x, double y, double z) {
        int count = 0;
        outer: for (int i = 0; i < size; i++) {
            Vec3 point = points[(start + i) % CAPACITY].position();
            if (!onRing(point, x, y, z)) continue;
            for (int j = 0; j < count; j++) {
                if (point.distanceTo(distinct[j]) <= .0001) continue outer;
            }
            distinct[count++] = point;
            if (count == distinct.length) return true;
        }
        return false;
    }

    private static boolean onRing(Vec3 point, double x, double y, double z) {
        double dx = point.x() - x, dz = point.z() - z;
        return Math.abs(point.y() - y) <= .01 && Math.abs(Math.sqrt(dx * dx + dz * dz) - 1.5) <= .02;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x() - b.x(), dz = a.z() - b.z();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
