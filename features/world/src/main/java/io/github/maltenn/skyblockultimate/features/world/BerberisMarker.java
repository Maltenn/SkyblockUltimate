package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.Arrays;
import java.util.Collection;

final class BerberisMarker {
    static final int LIMIT = 4;

    static final class Trail {
        private Vec3 position;
        private long last;
        private long sequence;
        private int still;
        private Vec3 settled;
        private Vec3 previous;
        private boolean guessed;

        Vec3 settled() { return settled; }
        Vec3 previous() { return previous; }
        boolean guessed() { return guessed; }
        Vec3 corner() {
            return settled != null ? settled : floor(position, 0);
        }

        private void snap(VisibleBlocks blocks, Collection<Vec3> known) {
            double best = 1.5;
            for (var bush : blocks.near(BerberisSignals.BLOCKS, 8)) {
                double d = bush.position().add(.5, .5, .5).distanceTo(position);
                if (d <= best) {
                    best = d;
                    settled = bush.position();
                }
            }
            for (var p : known) {
                double d = p.add(.5, .5, .5).distanceTo(position);
                if (d <= best) {
                    best = d;
                    settled = p;
                }
            }
            guessed = settled == null;
            if (guessed) settled = floor(position, -1);
        }
    }

    private final Trail[] trails = new Trail[LIMIT];
    private long sequence;
    private boolean dirty;

    Trail get(int i) { return trails[i]; }

    boolean any() {
        for (var t : trails) if (t != null) return true;
        return false;
    }

    void clear() {
        for (var t : trails) if (t != null) dirty = true;
        Arrays.fill(trails, null);
    }

    boolean changed() {
        boolean result = dirty;
        dirty = false;
        return result;
    }

    void remove(Vec3 spot) {
        for (int i = 0; i < LIMIT; i++) {
            if (trails[i] != null && spot.equals(trails[i].settled)) {
                trails[i] = null;
                dirty = true;
            }
        }
    }

    void expire(Vec3 feet, long now) {
        for (int i = 0; i < LIMIT; i++) {
            var t = trails[i];
            if (t != null && (now - t.last >= 600 || t.position.distanceTo(feet) > 24)) {
                trails[i] = null;
                dirty = true;
            }
        }
    }

    /** Returns a newly settled corner once. Moving packets retain the packet's own vector. */
    Vec3 spark(Vec3 p, long now, Vec3 feet, VisibleBlocks blocks, Collection<Vec3> known) {
        expire(feet, now);
        if (p.distanceTo(feet) > 24) return null;
        Trail newest = null;
        int slot = 0;
        for (int i = 0; i < LIMIT; i++) {
            var t = trails[i];
            if (trails[slot] != null && (t == null || t.sequence < trails[slot].sequence)) slot = i;
            if (t != null && (newest == null || t.sequence > newest.sequence) && p.distanceTo(t.position) <= 2.5)
                newest = t;
        }
        // A jump outside the cluster starts a separate trail with no inherited line.
        if (newest == null) {
            newest = new Trail();
            trails[slot] = newest;
            dirty = true;
        }
        var old = newest.position;
        newest.position = p;
        newest.last = now;
        newest.sequence = ++sequence;
        if (old == null) return null;
        if (newest.settled == null && (Math.floor(old.x()) != Math.floor(p.x())
                || Math.floor(old.y()) != Math.floor(p.y()) || Math.floor(old.z()) != Math.floor(p.z()))) dirty = true;
        if (old.distanceTo(p) > .2) {
            newest.still = 0;
            if (newest.settled != null) {
                newest.previous = newest.settled;
                newest.settled = null;
                dirty = true;
            }
            if (newest.previous != null && newest.previous.distanceTo(p) > 4) {
                newest.previous = null;
                dirty = true;
            }
        } else if (newest.settled == null && ++newest.still == 2) {
            newest.snap(blocks, known);
            dirty = true;
            return newest.settled;
        }
        return null;
    }

    private static Vec3 floor(Vec3 p, int dy) {
        return new Vec3(Math.floor(p.x()), Math.floor(p.y()) + dy, Math.floor(p.z()));
    }
}
