package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.List;

final class HotspotTrail {
    record Guess(Vec3 position, String source, HotspotRead.Spot live) {}

    private final Vec3[] points = new Vec3[64];
    private final double[][] totals = new double[4][7];
    private final double[][] equations = new double[4][7];
    private int size;
    private Vec3 eye;
    private long start;
    private long last;
    private boolean finished;
    private boolean valid;
    private double x, y, z;

    boolean start(Vec3 origin, long now) {
        if (size > 0 && now - last <= 200) return false;
        size = 0;
        eye = origin;
        start = now;
        finished = false;
        valid = false;
        return true;
    }

    boolean watching(long now) {
        return eye != null && now - start < 1500;
    }

    boolean ready(long now) {
        return !finished && size > 0 && now - last >= 400;
    }

    void flame(Vec3 p, int count, long now) {
        if (eye == null || finished || now < start || now - start > 1000 || count > 1 || size == points.length) return;
        if (size == 0) {
            if (p.distanceTo(eye) > 4) return;
        } else {
            if (now < last || ready(now)) return;
            // The game sends some flames again, also after newer ones.
            for (int i = 0; i < size; i++) if (p.distanceTo(points[i]) < .01) return;
            double gap = p.distanceTo(points[size - 1]);
            if (gap > 3) size = 0;
        }
        if (size == 0) for (var row : totals) Arrays.fill(row, 0);
        accumulate(size, p);
        points[size++] = p;
        last = now;
        valid = size >= 4 && solve();
    }

    Vec3 finish() {
        finished = true;
        return valid ? new Vec3(x, y, z) : null;
    }

    static HotspotRead.Spot live(Vec3 point, List<HotspotRead.Spot> spots) {
        HotspotRead.Spot best = null;
        double limit = 15;
        for (var spot : spots) {
            double distance = point.distanceTo(spot.position);
            if (distance <= limit) {
                best = spot;
                limit = distance;
            }
        }
        return best;
    }

    static Guess snap(Vec3 point, List<HotspotRead.Spot> spots, HotspotSpots learned) {
        var live = live(point, spots);
        if (live != null) return new Guess(live.position, "live", live);
        Vec3 seen = learned == null ? null : learned.nearby(point);
        return seen == null ? new Guess(point, "guess", null) : new Guess(seen, "seen", null);
    }

    // Each sample contributes a row v = [1,i,i²,i³]. Minimise squared residuals by solving
    // sum(v'v) C = sum(v' position) for all three columns of C with the same pivots.
    private void accumulate(int i, Vec3 p) {
        double weight = 1;
        for (var row : totals) {
            double power = weight;
            for (int j = 0; j < 4; j++) {
                row[j] += power;
                power *= i;
            }
            row[4] += weight * p.x();
            row[5] += weight * p.y();
            row[6] += weight * p.z();
            weight *= i;
        }
    }

    private boolean solve() {
        for (int i = 0; i < 4; i++) System.arraycopy(totals[i], 0, equations[i], 0, 7);
        for (int k = 0; k < 4; k++) {
            int pivot = k;
            for (int i = k + 1; i < 4; i++)
                if (Math.abs(equations[i][k]) > Math.abs(equations[pivot][k])) pivot = i;
            var row = equations[pivot];
            equations[pivot] = equations[k];
            equations[k] = row;
            double divisor = row[k];
            if (Math.abs(divisor) < 1e-10) return false;
            for (int j = k; j < 7; j++) row[j] /= divisor;
            for (int i = 0; i < 4; i++) {
                if (i == k) continue;
                double factor = equations[i][k];
                for (int j = k; j < 7; j++) equations[i][j] -= row[j] * factor;
            }
        }

        // Invert the launch offset (4 forward, 3 up). A cubic Bézier's initial derivative
        // is three times its first control offset, so dividing by blocks/sample gives end index.
        var d = equations[1];
        double horizontal = Math.hypot(d[4], d[6]);
        double speed = Math.hypot(horizontal, d[5]);
        if (speed < 1e-6) return false;
        double angle = -Math.atan2(d[5], horizontal);
        double pitch = angle + Math.asin(.75 * Math.cos(angle));
        double end = 3 * Math.sqrt(25 - 24 * Math.sin(pitch)) / speed;
        x = evaluate(4, end);
        y = evaluate(5, end);
        z = evaluate(6, end);
        Vec3 first = points[0];
        return Math.hypot(Math.hypot(x - first.x(), z - first.z()), y - first.y()) <= 400;
    }

    private double evaluate(int axis, double t) {
        return ((equations[3][axis] * t + equations[2][axis]) * t + equations[1][axis]) * t + equations[0][axis];
    }
}
