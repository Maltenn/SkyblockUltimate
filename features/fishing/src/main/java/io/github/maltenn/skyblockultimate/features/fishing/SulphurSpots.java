package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophySpotSignals.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

final class SulphurSpots {
    record Choice(Vec3 corner, double gap, boolean inside) {}

    static final int RANGE = 32;
    private static final Comparator<Vec3> ORDER = Comparator.comparingDouble(Vec3::x)
            .thenComparingDouble(Vec3::y).thenComparingDouble(Vec3::z);
    private final TreeSet<Vec3> seen = new TreeSet<>(ORDER);
    private final TreeSet<Vec3> mined = new TreeSet<>(ORDER);
    private Vec3 chosen;
    private boolean inside;

    /** Everything sighted so far. A block mined since then stays out until it is sighted anew. */
    void observe(List<SightedBlock> blocks) {
        seen.clear();
        for (var block : blocks) if (ORE.equals(block.block())) seen.add(block.position());
        mined.retainAll(seen);
        seen.removeAll(mined);
    }

    void grown(Vec3 corner) {
        mined.remove(corner);
    }

    void forget(Vec3 corner) {
        mined.add(corner);
        seen.remove(corner);
        if (corner.equals(chosen)) chosen = null;
    }

    Choice choose(Vec3 feet) {
        Vec3 best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var point : seen) {
            if (point.distanceTo(feet) > RANGE) continue;
            double candidate = gap(point, feet);
            if (candidate < distance) {
                best = point;
                distance = candidate;
            }
        }
        if (best == null) {
            chosen = null;
            return null;
        }
        if (chosen == null || !seen.contains(chosen) || chosen.distanceTo(feet) > RANGE || distance + 1 <= gap(chosen, feet)) {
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
