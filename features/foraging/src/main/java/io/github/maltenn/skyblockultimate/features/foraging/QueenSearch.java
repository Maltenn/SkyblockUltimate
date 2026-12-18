package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class QueenSearch {
    private Vec3 from;
    private Set<Integer> known;
    private long started;

    void start(Vec3 from, Set<Integer> known, long now) {
        this.from = from;
        this.known = Set.copyOf(known);
        started = now;
    }

    long elapsed(long now) {
        return now - started;
    }

    boolean expired(long now, long windowMillis) {
        return elapsed(now) > windowMillis;
    }

    Optional<Mob> pick(List<Mob> queens, long now, double range, long windowMillis) {
        if (expired(now, windowMillis)) return Optional.empty();
        Mob nearest = null;
        for (Mob queen : queens) {
            if (known.contains(queen.id())) continue;
            double distance = from.distanceTo(queen.position());
            if (distance <= range) {
                nearest = queen;
                range = distance;
            }
        }
        return Optional.ofNullable(nearest);
    }
}
