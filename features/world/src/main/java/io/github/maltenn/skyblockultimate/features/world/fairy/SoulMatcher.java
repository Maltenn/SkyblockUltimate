package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record SoulMatcher(Vec3 feet, boolean fresh, long clickedAt) {
    boolean expired(long now) { return now - clickedAt >= 5000; }

    Optional<Pos> resolve(List<Pos> points, Set<Pos> found, long now) {
        if (expired(now)) return Optional.empty();
        // A duplicate click on the closest known soul must not consume its neighbour.
        Vec3 above = feet.add(0, 2, 0);
        Pos closest = null, high = null;
        double distance = Double.POSITIVE_INFINITY, elevated = Double.POSITIVE_INFINITY;
        for (Pos p : points) {
            if (fresh && found.contains(p)) continue;
            double d = p.squared(feet);
            if (d < distance) {
                closest = p;
                distance = d;
            }
            d = p.squared(above);
            if (d < elevated) {
                high = p;
                elevated = d;
            }
        }
        Pos hit = distance <= 36 ? closest : elevated <= 36 ? high : distance <= 100 ? closest : null;
        return hit == null || found.contains(hit) ? Optional.empty() : Optional.of(hit);
    }
}
