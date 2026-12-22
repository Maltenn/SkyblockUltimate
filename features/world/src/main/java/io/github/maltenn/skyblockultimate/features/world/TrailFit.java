package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;

/** Polynomial regression against the zero-based particle index. */
final class TrailFit {
    private final double[][] coefficients;
    private final double rms;

    private TrailFit(double[][] coefficients, List<Vec3> points) {
        this.coefficients = coefficients;
        double sum = 0;
        for (int i = 0; i < points.size(); i++) {
            double error = at(i).distanceTo(points.get(i));
            sum += error * error;
        }
        rms = Math.sqrt(sum / points.size());
    }

    static Optional<TrailFit> cubic(List<Vec3> points) { return fit(points, 3); }

    static Optional<TrailFit> fit(List<Vec3> points, int degree) {
        int size = degree + 1;
        if (degree < 0 || points.size() <= degree) return Optional.empty();
        // Normal equations with three right hand sides share the same pivots.
        double[][] a = new double[size][size + 3];
        for (int i = 0; i < points.size(); i++) {
            Vec3 point = points.get(i);
            double power = 1;
            for (double[] row : a) {
                double term = power;
                for (int j = 0; j < size; j++) {
                    row[j] += term;
                    term *= i;
                }
                row[size] += power * point.x();
                row[size + 1] += power * point.y();
                row[size + 2] += power * point.z();
                power *= i;
            }
        }
        for (int col = 0; col < size; col++) {
            int pivot = col;
            for (int i = col + 1; i < size; i++)
                if (Math.abs(a[i][col]) > Math.abs(a[pivot][col])) pivot = i;
            double[] row = a[pivot];
            a[pivot] = a[col];
            a[col] = row;
            double divisor = row[col];
            if (Math.abs(divisor) < 1e-12) return Optional.empty();
            for (int j = col; j < row.length; j++) row[j] /= divisor;
            for (double[] other : a) {
                if (row == other) continue;
                double factor = other[col];
                for (int j = col; j < row.length; j++) other[j] -= factor * row[j];
            }
        }
        return Optional.of(new TrailFit(a, points));
    }

    double rms() { return rms; }
    Vec3 at(double index) { return evaluate(index, false); }
    Vec3 tangent(double index) { return evaluate(index, true); }

    private Vec3 evaluate(double index, boolean derivative) {
        double x = 0, y = 0, z = 0;
        int size = coefficients.length;
        for (int i = size - 1; i >= (derivative ? 1 : 0); i--) {
            double scale = derivative ? i : 1;
            x = x * index + scale * coefficients[i][size];
            y = y * index + scale * coefficients[i][size + 1];
            z = z * index + scale * coefficients[i][size + 2];
        }
        return new Vec3(x, y, z);
    }

    /** Recover client pitch in degrees for a tangent parallel to 4*look + lift*up (spade lift 3). */
    static double pitchFromTangent(Vec3 tangent, double lift) {
        double horizontal = Math.hypot(tangent.x(), tangent.z());
        double low = -90, high = 90;
        for (int i = 0; i < 50; i++) {
            double mid = (low + high) / 2, angle = Math.toRadians(mid);
            if ((lift - 4 * Math.sin(angle)) * horizontal > 4 * Math.cos(angle) * tangent.y()) low = mid;
            else high = mid;
        }
        return (low + high) / 2;
    }

    static Vec3 lookFromAngles(float yaw, float pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }
}
