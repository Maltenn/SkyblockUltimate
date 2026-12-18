package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Floor Drop spots from minecraft:happy_villager particles, block at particle y - 1
 * (Skyblocker FloorDrops.java uses the same offset). Unverified live. */
final class FloorDropSpots {
    private static final int MAX_SPOTS = 16;
    private static final int MAX_PER_SECOND = 200;
    private static final long CONFIRM_MS = 5_000;

    record Spot(int x, int y, int z, int particles, long first, long last, boolean confirmed) {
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
                    old.confirmed || count >= minParticles);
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
