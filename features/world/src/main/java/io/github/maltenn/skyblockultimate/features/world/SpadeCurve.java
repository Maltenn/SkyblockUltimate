package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * Inverts the spade cubic Bezier. Measured geometry and constants from SBO SpadeCurve.kt
 * (Apache-2.0). Independent implementation using bracketed roots, no code adapted.
 */
final class SpadeCurve {
    static final double STEP_LENGTH = 1.8875, PIECE_T = .05, TOLERANCE = 1e-4;
    static final int PIECES = 19, MAX_STEPS = 260;

    record Fit(int x, int y, int z) {
        Vec3 top() { return new Vec3(x + .5, y + 1, z + .5); }

        static Fit nearest(Vec3 end) {
            return new Fit((int) Math.floor(end.x()), (int) Math.round(end.y() - 1), (int) Math.floor(end.z()));
        }
    }

    private final Vec3 origin;
    private final double dx, dy, dz;

    SpadeCurve(Vec3 p0, Vec3 look) {
        origin = p0;
        dx = 4 * look.x();
        dy = 4 * look.y();
        dz = 4 * look.z();
    }

    private static double weight(double t) { return t * t * (3 - 2 * t); }

    Vec3 at(Vec3 end, double t) {
        double lift = 3 * t * (1 - t), along = lift * (1 - t), w = weight(t);
        return origin.add(along * dx + w * (end.x() - origin.x()),
                along * dy + 3 * lift + w * (end.y() - origin.y()),
                along * dz + w * (end.z() - origin.z()));
    }

    double steps(Vec3 end) {
        return steps(end.x() - origin.x(), end.y() - origin.y(), end.z() - origin.z());
    }

    // The measured length omits the last segment from .95 to 1.
    private double steps(double x, double y, double z) {
        double length = 0, px = 0, py = 0, pz = 0;
        for (int i = 1; i <= PIECES; i++) {
            double t = i * PIECE_T, lift = 3 * t * (1 - t), along = lift * (1 - t), w = weight(t);
            double a = along * dx + w * x, b = along * dy + 3 * lift + w * y, c = along * dz + w * z;
            length += Math.sqrt(square(a - px) + square(b - py) + square(c - pz));
            px = a;
            py = b;
            pz = c;
        }
        return length / STEP_LENGTH;
    }

    private static double square(double x) { return x * x; }

    static boolean possible(Vec3 start, Vec3 end, double n) {
        return n > 0 && n <= MAX_STEPS && end.y() >= 0 && end.y() <= 255 && end.y() >= start.y() - 60
                && square(start.x() - end.x()) + square(start.z() - end.z()) <= 400 * 400;
    }

    double error(List<Vec3> points, int x, int y, int z) {
        Vec3 end = new Fit(x, y, z).top();
        double n = steps(end);
        if (!possible(origin, end, n)) return Double.POSITIVE_INFINITY;
        double worst = 0;
        for (int i = 0; i < points.size(); i++)
            worst = Math.max(worst, at(end, i / n).distanceTo(points.get(i)));
        return worst;
    }

    // At fixed n the unknown displacement has scalar coefficient w on each axis.
    private double residual(List<Vec3> points, double n, double[] end) {
        double x = 0, y = 0, z = 0, sum = 0;
        for (int i = 1; i < points.size(); i++) {
            Vec3 p = points.get(i);
            double t = i / n, lift = 3 * t * (1 - t), along = lift * (1 - t), w = weight(t);
            x += w * (p.x() - origin.x() - along * dx);
            y += w * (p.y() - origin.y() - along * dy - 3 * lift);
            z += w * (p.z() - origin.z() - along * dz);
            sum += w * w;
        }
        end[0] = x / sum;
        end[1] = y / sum;
        end[2] = z / sum;
        return steps(end[0], end[1], end[2]) - n;
    }

    List<Fit> fits(List<Vec3> points) {
        if (points.size() < 2) return List.of();
        List<Fit> results = new ArrayList<>();
        double[] end = new double[3];
        double start = Math.max(1, points.size() - 1);
        double prev = residual(points, start, end);
        for (double n = start + .25; n <= MAX_STEPS; n += .25) {
            double next = residual(points, n, end);
            if (prev * next <= 0) {
                double low = n - .25, high = n;
                while (high - low > 1e-6) {
                    double mid = (low + high) / 2;
                    if (prev * residual(points, mid, end) <= 0) high = mid;
                    else low = mid;
                }
                checkNeighbours(points, Fit.nearest(origin.add(end[0], end[1], end[2])), results);
            }
            prev = next;
        }
        return results;
    }

    private void checkNeighbours(List<Vec3> points, Fit block, List<Fit> results) {
        for (int x = block.x - 1; x <= block.x + 1; x++)
            for (int y = block.y - 1; y <= block.y + 1; y++)
                for (int z = block.z - 1; z <= block.z + 1; z++)
                    if (error(points, x, y, z) <= TOLERANCE) {
                        Fit fit = new Fit(x, y, z);
                        if (!results.contains(fit)) results.add(fit);
                    }
    }
}
