package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophySpotSignals.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

final class SulphurSpots {
    record Choice(Vec3 corner, double gap, boolean inside) {}

    private static final Comparator<Vec3> ORDER = Comparator.comparingDouble(Vec3::x)
            .thenComparingDouble(Vec3::y).thenComparingDouble(Vec3::z);
    private final TreeSet<Vec3> seen = new TreeSet<>(ORDER);
    private Vec3 chosen;
    private boolean inside;

    void observe(List<VisibleBlock> blocks, Vec3 feet) {
        // Nearest first. Make room for fresh sightings even when old ones are behind us.
        for (var block : blocks) {
            if (!ORE.equals(block.block()) || !seen.add(block.position())) continue;
            if (seen.size() > 32) {
                Vec3 worst = null;
                for (var p : seen) {
                    if (!p.equals(chosen) && (worst == null || gap(p, feet) >= gap(worst, feet))) worst = p;
                }
                seen.remove(worst);
            }
        }
    }

    void forget(Vec3 corner) {
        seen.remove(corner);
        if (corner.equals(chosen)) chosen = null;
    }

    Choice choose(Vec3 feet) {
        seen.removeIf(p -> p.distanceTo(feet) > 12);
        if (seen.isEmpty()) {
            chosen = null;
            return null;
        }
        Vec3 best = seen.first();
        double distance = gap(best, feet);
        for (var point : seen) {
            double candidate = gap(point, feet);
            if (candidate < distance) {
                best = point;
                distance = candidate;
            }
        }
        if (chosen == null || !seen.contains(chosen) || distance + 1 <= gap(chosen, feet)) {
            chosen = best;
            inside = false;
        }
        double current = gap(chosen, feet);
        inside = current <= (inside ? .25 : 0);
        return new Choice(chosen, inside ? 0 : current, inside);
    }

    static double gap(Vec3 corner, Vec3 feet) {
        double x = axis(corner.x(), feet.x());
        double y = axis(corner.y(), feet.y());
        double z = axis(corner.z(), feet.z());
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static double axis(double block, double feet) {
        return Math.max(0, Math.max(block - REACH - feet, feet - (block + 1 + REACH)));
    }
}
