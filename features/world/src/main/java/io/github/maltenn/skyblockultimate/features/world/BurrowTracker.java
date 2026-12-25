package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client-thread accumulator. Only transitions produce events, ordinary samples return null. */
final class BurrowTracker {
    private static final int BLOCK_BELOW = 1; // Unverified particle height above grass.
    static final int SCAN_RANGE = 28, SCAN_MILLIS = 3000;
    /** SBO DianaChainClock and Skysoft DianaBurrowStorage: how long an unseen burrow is still worth a trip. */
    static final long KEEP = 30 * 60_000L;
    private static final BurrowKind[] KINDS = {BurrowKind.START, BurrowKind.MOB, BurrowKind.TREASURE, BurrowKind.UNKNOWN};
    private final List<Cluster> clusters = new ArrayList<>();
    // Keep distant markers even if new candidates displace them from the bounded sample window.
    private final Map<Block, Cluster> confirmed = new LinkedHashMap<>();
    private long sequence;

    record Burrow(String id, int x, int y, int z, BurrowKind kind, Vec3 centre, long first, long last) {}
    record Event(Burrow burrow, BurrowKind from, String reason) {}
    // Only the lookup probe changes. Keys inserted in confirmed stay fixed.
    private final Block probe = new Block(0, 0, 0);

    private static final class Block {
        private int x, y, z;

        Block(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override public int hashCode() { return (x * 31 + y) * 31 + z; }

        @Override public boolean equals(Object other) {
            return other instanceof Block b && x == b.x && y == b.y && z == b.z;
        }
    }

    private static double square(double n) { return n * n; }

    private static final class Cluster {
        final long first;
        final String id;
        final int[] votes = new int[KINDS.length];
        final long[] puff = new long[KINDS.length];
        long last, ignoreUntil, near = -1;
        Block block;
        private Burrow view;
        double x, y, z, xx, zz, kindHeight;
        int count, samples, totalVotes;
        BurrowKind kind = BurrowKind.UNKNOWN;

        Cluster(long sequence, long now) {
            first = now;
            id = Long.toString(sequence);
        }

        int bx() { return (int) Math.floor(x / count); }
        int by() { return (int) Math.floor(samples < 4 ? y / count : kindHeight / samples) - BLOCK_BELOW; }
        int bz() { return (int) Math.floor(z / count); }

        Burrow snapshot() {
            int x = bx(), y = by(), z = bz();
            if (view == null || view.last != last || view.kind != kind || view.x != x || view.y != y || view.z != z)
                view = new Burrow(id, x, y, z, kind, new Vec3(x + .5, y + 1, z + .5), first, last);
            return view;
        }

        boolean ready() {
            if (count < 8 || puff[BurrowKind.UNKNOWN.ordinal()] - first < 500) return false;
            double variance = (xx + zz) / count - square(x / count) - square(z / count);
            return variance >= square(.15) && variance <= square(.9);
        }

        void merge(Cluster other) {
            last = Math.max(last, other.last);
            x += other.x;
            y += other.y;
            z += other.z;
            xx += other.xx;
            zz += other.zz;
            count += other.count;
            samples += other.samples;
            kindHeight += other.kindHeight;
            for (BurrowKind signal : KINDS) {
                int i = signal.ordinal();
                int extra = other.votes[i];
                if (extra > 0 && votes[i] > 0 && Math.abs(puff[i] - other.puff[i]) <= 150) extra--;
                votes[i] += extra;
                puff[i] = Math.max(puff[i], other.puff[i]);
                if (signal != BurrowKind.UNKNOWN) totalVotes += extra;
            }
            for (BurrowKind signal : KINDS) if (signal != BurrowKind.UNKNOWN) classify(signal);
        }

        void observe(BurrowKind signal, Vec3 p, long now) {
            if (signal == BurrowKind.UNKNOWN) {
                count++;
                x += p.x();
                y += p.y();
                z += p.z();
                xx += square(p.x());
                zz += square(p.z());
                last = now;
            } else {
                samples++;
                kindHeight += p.y();
            }
            int i = signal.ordinal();
            if (votes[i] > 0 && now - puff[i] <= 150) return;
            puff[i] = now;
            votes[i]++;
            if (signal == BurrowKind.UNKNOWN) return;
            totalVotes++;
            classify(signal);
        }

        void classify(BurrowKind signal) {
            int i = signal.ordinal();
            if (kind == BurrowKind.UNKNOWN
                    ? votes[i] >= 2 && votes[i] * 3 >= totalVotes * 2
                    : votes[i] >= votes[kind.ordinal()] + 3) kind = signal;
        }
    }

    Event particle(String type, Vec3 pos, Vec3 player, long now) {
        if (pos.distanceTo(player) > 40) return null;
        if (BurrowParticles.SMOKE.equals(type)) return smoke(pos, now);
        boolean enchant = BurrowParticles.ENCHANT.equals(type);
        BurrowKind signal = BurrowParticles.kind(type);
        if (!enchant && signal == BurrowKind.UNKNOWN) return null;
        Cluster best = null;
        Cluster oldest = null;
        double nearest = Double.POSITIVE_INFINITY;
        Cluster leastRecent = null;
        for (int i = clusters.size() - 1; i >= 0; i--) {
            Cluster c = clusters.get(i);
            if (c.ignoreUntil != 0) {
                if (now >= c.ignoreUntil) {
                    clusters.remove(i);
                    continue;
                }
            } else if (c.block == null) {
                if (now - c.last >= 5000) {
                    clusters.remove(i);
                    continue;
                }
                oldest = c;
            } else if (leastRecent == null || c.last < leastRecent.last) leastRecent = c;
            double dy = pos.y() - c.y / c.count;
            if (Math.abs(dy) > (enchant ? 1.5 : 1)) continue;
            double side = square(pos.x() - c.x / c.count) + square(pos.z() - c.z / c.count);
            if (side > (enchant ? square(1.6) : 1)) continue;
            double distance = side + dy * dy;
            if (distance < nearest) {
                nearest = distance;
                best = c;
            }
        }
        if (best == null) {
            if (!enchant) return null;
            if (clusters.size() >= 64) {
                if (oldest != null) clusters.remove(oldest);
                else if (leastRecent != null) clusters.remove(leastRecent);
                else return null;
            }
            best = new Cluster(++sequence, now);
            clusters.add(best);
        }
        if (best.ignoreUntil != 0) return null;
        BurrowKind before = best.kind;
        best.observe(signal, pos, now);
        boolean fresh = best.block == null;
        if (fresh && !best.ready()) return null;
        if (fresh || best.block.x != best.bx() || best.block.y != best.by() || best.block.z != best.bz()) {
            if (!fresh) confirmed.remove(best.block);
            best.block = new Block(best.bx(), best.by(), best.bz());
            Cluster other = confirmed.get(best.block);
            if (other != null) {
                if (fresh || other.first <= best.first) {
                    before = other.kind;
                    other.merge(best);
                    clusters.remove(best);
                    if (!clusters.contains(other)) clusters.add(other);
                    best = other;
                } else {
                    best.merge(other);
                    clusters.remove(other);
                }
                fresh = false;
            }
            confirmed.put(best.block, best);
        }
        if (fresh) return new Event(best.snapshot(), null, null);
        return before == best.kind ? null : new Event(best.snapshot(), before, null);
    }

    Event smoke(Vec3 pos, long now) {
        // Search block tops directly, including markers outside the sample window.
        for (int x = (int) Math.ceil(pos.x() - 1.5); x <= pos.x() + .5; x++) {
            for (int z = (int) Math.ceil(pos.z() - 1.5); z <= pos.z() + .5; z++) {
                if (square(pos.x() - x - .5) + square(pos.z() - z - .5) > 1) continue;
                probe.x = x;
                probe.z = z;
                for (int y = (int) Math.ceil(pos.y() - 3); y <= pos.y() + 1; y++) {
                    probe.y = y;
                    Cluster c = confirmed.get(probe);
                    if (c != null) return remove(c, "smoke", now);
                }
            }
        }
        return null;
    }

    Event dug(Vec3 player, long now) { return take(player, "dug", now); }

    /** Dying to its mob ends the burrow too, and no smoke tells it. Source: SBO 153489e6 (Apache-2.0). */
    Event died(Vec3 mob, long now) { return take(mob, "died", now); }

    private Event take(Vec3 player, String reason, long now) {
        boolean died = reason.equals("died");
        Cluster nearest = null;
        double range = 4;
        for (Cluster c : confirmed.values()) {
            if (died && c.kind != BurrowKind.MOB && c.kind != BurrowKind.UNKNOWN) continue;
            double d = c.snapshot().centre.distanceTo(player);
            if (d <= range) {
                nearest = c;
                range = d;
            }
        }
        return nearest == null ? null : remove(nearest, reason, now);
    }

    private Event remove(Cluster c, String reason, long now) {
        confirmed.remove(c.block);
        c.block = null;
        c.ignoreUntil = now + 2000;
        if (!clusters.contains(c)) {
            if (clusters.size() >= 64) clusters.removeFirst();
            clusters.add(c);
        }
        Burrow block = c.snapshot();
        return new Event(block, null, reason);
    }

    // A negative spadeSince means the player put the spade away.
    List<Event> expire(Vec3 player, long spadeSince, long now) {
        clusters.removeIf(c -> c.ignoreUntil != 0 ? now >= c.ignoreUntil : c.block == null && now - c.last >= 5000);
        if (confirmed.isEmpty()) return List.of();
        List<Cluster> gone = List.of();
        for (Cluster c : confirmed.values()) {
            boolean near = spadeSince >= 0 && square(c.bx() + .5 - player.x()) + square(c.by() + 1 - player.y())
                    + square(c.bz() + .5 - player.z()) <= SCAN_RANGE * SCAN_RANGE;
            if (!near) c.near = -1;
            else if (c.near < 0) c.near = now;
            // The silence starts on arrival. Particles do not reach a player who was too far away.
            boolean silent = near && now - c.last >= 4000 && now - Math.max(c.near, spadeSince) >= SCAN_MILLIS;
            if (silent || now - c.last >= KEEP) {
                if (gone.isEmpty()) gone = new ArrayList<>();
                gone.add(c);
            }
        }
        if (gone.isEmpty()) return List.of();
        var events = new ArrayList<Event>();
        for (Cluster c : gone) events.add(remove(c, "gone", now));
        return events;
    }

    List<Burrow> burrows() {
        if (confirmed.isEmpty()) return List.of();
        var all = new ArrayList<Burrow>(confirmed.size());
        for (Cluster c : confirmed.values()) all.add(c.snapshot());
        return all;
    }

    /**
     * Burrows belong to the player and stay after a lobby change. Half-seen ones do not. The found ones stay in the
     * sample window too: their particles in the next lobby are more of the same, not a second burrow beside them.
     */
    void leave() {
        clusters.removeIf(c -> c.block == null);
        for (Cluster c : confirmed.values()) c.near = -1;
    }

    void reset() {
        clusters.clear();
        confirmed.clear();
    }
}
