package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.HubLandings.Landing;
import java.util.List;

/** One bounded dig interval. At two ticks per sample the buffer covers twenty seconds. */
final class TripWatch {
    record Trip(double seconds, String warpId, Vec3 from, Vec3 landing) {}

    private static final int SIZE = 100;
    private final double[] x = new double[SIZE], y = new double[SIZE], z = new double[SIZE];
    private final long[] elapsed = new long[SIZE];
    private Vec3 start;
    private long began;
    private int count, jump;
    private Landing warp;

    void start(Vec3 at, long now) {
        start = at;
        began = now;
        count = 0;
        warp = null;
    }

    void abort() { start = null; }

    boolean open(long now) {
        if (now < began || now - began > 20_000) abort();
        return start != null;
    }

    void sample(Vec3 feet, long now, List<Landing> landings) {
        if (!open(now)) return;
        int prev = (count + SIZE - 1) % SIZE;
        double dx = feet.x() - (count == 0 ? start.x() : x[prev]);
        double dz = feet.z() - (count == 0 ? start.z() : z[prev]);
        if (dx * dx + dz * dz > 225) {
            for (int i = 0; i < landings.size(); i++) {
                Landing candidate = landings.get(i);
                if (feet.distanceTo(candidate.point()) <= 3) {
                    warp = candidate;
                    jump = count;
                    break;
                }
            }
        }
        int slot = count++ % SIZE;
        x[slot] = feet.x();
        y[slot] = feet.y();
        z[slot] = feet.z();
        elapsed[slot] = now - began;
    }

    Trip finish(Vec3 dug, long now) {
        if (!open(now)) return null;
        Vec3 from = start;
        abort();
        for (int i = Math.max(0, count - SIZE); i < count; i++) {
            int slot = i % SIZE;
            double dx = x[slot] - dug.x(), dy = y[slot] - dug.y(), dz = z[slot] - dug.z();
            if (dx * dx + dy * dy + dz * dz > 5.5 * 5.5) continue;
            double seconds = elapsed[slot] / 1000.0;
            if (warp != null && jump <= i) return new Trip(seconds, warp.id(), from, warp.point());
            if (WarpPlanner.distance(from, dug, true) < 40) return null;
            return new Trip(seconds, null, from, null);
        }
        return null;
    }
}
