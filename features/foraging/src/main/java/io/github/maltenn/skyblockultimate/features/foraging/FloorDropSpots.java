package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/** Floor Drop spots from minecraft:happy_villager particles, block at particle y - 1
 * (Skyblocker FloorDrops.java uses the same offset). Unverified live. */
final class FloorDropSpots {
    private static final int MAX_SPOTS = 16;
    private static final int MAX_PER_SECOND = 200;
    private static final long CONFIRM_MS = 5_000;

    record Spot(int x, int y, int z, int particles, long first, long last, boolean confirmed, boolean backed) {
        Spot(int x, int y, int z, int particles, long first, long last, boolean confirmed) {
            this(x, y, z, particles, first, last, confirmed, false);
        }

        Vec3 corner() { return new Vec3(x, y, z); }
        Vec3 centre() { return new Vec3(x + .5, y + .5, z + .5); }
    }

    private final List<Spot> spots = new ArrayList<>();
    private final int minParticles;
    private long second;
    private int offers;

    FloorDropSpots(int minParticles) {
        this.minParticles = minParticles;
    }

    Optional<Spot> offer(Vec3 particle, long now) {
        return offer(particle, now, Long.MAX_VALUE);
    }

    Optional<Spot> offer(Vec3 particle, long now, long lingerMs) {
        if (second != now / 1000) {
            second = now / 1000;
            offers = 0;
        }
        if (++offers > MAX_PER_SECOND) return Optional.empty();
        // A sparkle between refresh ticks must not revive an expired confirmation.
        expire(now, lingerMs);
        int x = (int) Math.floor(particle.x());
        int y = (int) Math.floor(particle.y() - 1);
        int z = (int) Math.floor(particle.z());
        int nearest = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < spots.size(); i++) {
            Spot s = spots.get(i);
            double dx = x - s.x, dy = y - s.y, dz = z - s.z;
            double horizontal = dx * dx + dz * dz;
            double squared = horizontal + dy * dy;
            if (horizontal <= 1.5 * 1.5 && Math.abs(dy) <= 1 && squared < best) {
                best = squared;
                nearest = i;
            }
        }
        Spot next;
        if (nearest < 0) {
            if (spots.size() == MAX_SPOTS) spots.removeFirst();
            next = new Spot(x, y, z, 1, now, now, minParticles == 1);
            spots.add(next);
        } else {
            Spot old = spots.get(nearest);
            boolean restart = !old.confirmed && now - old.first > CONFIRM_MS;
            int count = restart ? 1 : old.particles + 1;
            next = new Spot(old.x, old.y, old.z, count, restart ? now : old.first, now,
                    old.confirmed || count >= minParticles, old.backed);
            spots.set(nearest, next);
            if (old.confirmed) return Optional.empty();
        }
        return next.confirmed ? Optional.of(next) : Optional.empty();
    }

    private void expire(long now, long lingerMs) {
        spots.removeIf(s -> now - s.last >= lingerMs);
    }

    List<Spot> live(long now, long lingerMs) {
        expire(now, lingerMs);
        return spots.stream().filter(Spot::confirmed).toList();
    }

    /**
     * Matches the spots against the string displays in sight range: three in one block are a Floor Drop
     * (Skyblocker FloorDrops.java and Skysoft FloorDropHighlighter.kt). A match moves the spot to that block
     * and keeps it alive between sparkles; one that lost its strings this close by has been taken.
     */
    boolean displays(List<Vec3> strings, Vec3 feet, double sure, long now) {
        var counts = new HashMap<Vec3, Integer>();
        for (Vec3 p : strings) {
            counts.merge(new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z())), 1, Integer::sum);
        }
        boolean changed = false;
        for (int i = spots.size() - 1; i >= 0; i--) {
            Spot s = spots.get(i);
            Vec3 match = null;
            for (var entry : counts.entrySet()) {
                Vec3 p = entry.getKey();
                if (entry.getValue() != 3 || Math.abs(p.x() - s.x) > 1 || Math.abs(p.y() - s.y) > 1
                        || Math.abs(p.z() - s.z) > 1) continue;
                if (match == null || p.distanceTo(s.corner()) < match.distanceTo(s.corner())) match = p;
            }
            if (match != null) {
                changed |= !s.backed || !match.equals(s.corner());
                spots.set(i, new Spot((int) match.x(), (int) match.y(), (int) match.z(), s.particles, s.first, now,
                        s.confirmed, true));
                counts.remove(match);
            } else if (s.backed && s.centre().distanceTo(feet) <= sure) {
                spots.remove(i);
                changed = true;
            }
        }
        return changed;
    }

    List<Spot> live(long now, long lingerMs, boolean onlyBacked) {
        return live(now, lingerMs).stream().filter(s -> s.backed || !onlyBacked).toList();
    }

    boolean removeAt(int x, int y, int z) {
        return spots.removeIf(s -> s.x == x && s.z == z && (s.y == y || s.y == y - 1));
    }

    Optional<Spot> removeNearest(Vec3 feet, double maxBlocks) {
        var nearest = spots.stream().min(Comparator.comparingDouble(s -> s.centre().distanceTo(feet)))
                .filter(s -> s.centre().distanceTo(feet) <= maxBlocks);
        nearest.ifPresent(spots::remove);
        return nearest;
    }

    void clear() {
        spots.clear();
        offers = 0;
    }

    boolean empty() { return spots.isEmpty(); }
}
