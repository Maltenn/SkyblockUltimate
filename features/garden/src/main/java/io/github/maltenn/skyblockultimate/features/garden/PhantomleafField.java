package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class PhantomleafField {
    static final int Y = 74;

    record Spot(int x, int z) {
        double distance(Vec3 player) {
            return Math.hypot(player.x() - x - 0.5, player.z() - z - 0.5);
        }

        String coordinates() {
            return x + "," + Y + "," + z;
        }
    }

    private Set<Spot> spots = Set.of();

    Set<Spot> spots() {
        return spots;
    }

    boolean narrow(Vec3 player, double distance, double tolerance) {
        if (!spots.isEmpty()) {
            var kept = new HashSet<>(spots);
            kept.removeIf(s -> Math.abs(s.distance(player) - distance) > tolerance);
            if (!kept.isEmpty()) {
                spots = Set.copyOf(kept);
                return false;
            }
        }
        boolean restart = !spots.isEmpty();
        double outer = distance + tolerance;
        double inner = Math.max(0, distance - tolerance);
        double cx = player.x() - 0.5;
        double cz = player.z() - 0.5;
        var ring = new HashSet<Spot>();
        // Each vertical slice of the annulus contains at most two intervals.
        for (int x = (int) Math.ceil(cx - outer); x <= cx + outer; x++) {
            double dx2 = (x - cx) * (x - cx);
            double near = Math.sqrt(Math.max(0, inner * inner - dx2));
            double far = Math.sqrt(Math.max(0, outer * outer - dx2));
            add(ring, x, cz - far, cz - near);
            add(ring, x, cz + near, cz + far);
        }
        spots = Set.copyOf(ring);
        return restart;
    }

    private static void add(Set<Spot> ring, int x, double low, double high) {
        for (int z = (int) Math.ceil(low); z <= high; z++) ring.add(new Spot(x, z));
    }
}
