package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Geometry in world coordinates. No assumptions about which way the player was facing. */
final class CompassSolver {
    private static final double PARALLEL = Math.cos(Math.toRadians(3));
    private static final double WIDTH = 2.5;
    private static final Vec3 MIN = new Vec3(202, 31, 202);
    private static final Vec3 MAX = new Vec3(823, 188, 823);
    private static final Vec3 DOOR = new Vec3(-57, 36, -21);

    private CompassSolver() {}

    record Ray(Vec3 eye, Vec3 direction) {
        Ray {
            direction = unit(direction);
        }

        double distance(Vec3 p) {
            Vec3 v = minus(p, eye);
            return v.distanceTo(scale(direction, Math.max(0, dot(v, direction))));
        }
    }

    record Answer(Vec3 point, double error) {}
    record Destination(String name, Vec3 point) {}

    // Provisional Hollows map, with the underground layer taking precedence.
    private record Zone(int x0, int x1, int y0, int y1, int z0, int z1, String name) {
        boolean contains(Vec3 p) {
            return x0 <= p.x() && p.x() < x1 && y0 <= p.y() && p.y() < y1 && z0 <= p.z() && p.z() < z1;
        }
    }

    private static final List<Zone> ZONES = List.of(
            new Zone(202, 824, 31, 64, 202, 824, "Khazad-dum"),
            // With all five crystals found the compass points here. The four zones meet in its middle.
            new Zone(473, 553, 64, 189, 473, 553, "Crystal Nucleus"),
            new Zone(202, 512, 64, 189, 202, 512, "Jungle"),
            new Zone(512, 824, 64, 189, 202, 512, "Mines of Divan"),
            new Zone(202, 512, 64, 189, 512, 824, "Goblin"),
            new Zone(512, 824, 64, 189, 512, 824, "Lost Precursor City"));

    static Destination destination(Vec3 point, Optional<Boolean> key, Optional<Boolean> scent) {
        String zone = ZONES.stream().filter(z -> z.contains(point)).findFirst().orElseThrow().name();
        return switch (zone) {
            case "Jungle" -> new Destination(key.map(k -> k ? "Jungle Temple" : "Odawa")
                    .orElse("Jungle Temple / Odawa"), key.orElse(false) ? clamp(plus(point, DOOR)) : point);
            case "Goblin" -> new Destination(scent.map(s -> s ? "Goblin Queen's Den" : "King Yolkar")
                    .orElse("Goblin Queen's Den / King Yolkar"), point);
            default -> new Destination(zone, point);
        };
    }

    /** Find a forward cluster anchored close to the eye, then refit without off-axis points. */
    static Optional<Ray> fit(Vec3 eye, List<Vec3> points) {
        List<Vec3> best = List.of();
        double lowest = Double.POSITIVE_INFINITY;
        for (Vec3 point : points) {
            if (point.distanceTo(eye) < 0.01) continue;
            Ray candidate = new Ray(eye, minus(point, eye));
            List<Vec3> group = cluster(candidate, points);
            if (group.size() < 8 || group.size() < best.size()) continue;
            double cost = group.stream().mapToDouble(p -> square(candidate.distance(p))).sum();
            if (group.size() > best.size() || cost < lowest) {
                best = group;
                lowest = cost;
            }
        }
        if (best.isEmpty()) return Optional.empty();
        for (int pass = 0; pass < 8; pass++) {
            Ray ray = principal(eye, best);
            if (ray == null) return Optional.empty();
            List<Vec3> kept = cluster(ray, best);
            if (kept.size() < 8) return Optional.empty();
            if (kept.size() == best.size()) return Optional.of(ray);
            best = kept;
        }
        return Optional.empty();
    }

    private static List<Vec3> cluster(Ray ray, List<Vec3> points) {
        List<Vec3> kept = new ArrayList<>();
        for (Vec3 p : points) {
            if (kept.isEmpty() && p.distanceTo(ray.eye) > 4) continue;
            if (dot(minus(p, ray.eye), ray.direction) >= 0 && ray.distance(p) <= WIDTH) kept.add(p);
        }
        return kept;
    }

    // Power iteration on the centered covariance, starting along the observed trail.
    private static Ray principal(Vec3 eye, List<Vec3> points) {
        Vec3 center = scale(points.stream().reduce(CompassSolver::plus).orElseThrow(), 1.0 / points.size());
        Vec3 axis = minus(center, eye);
        for (int i = 0; i < 20; i++) {
            Vec3 next = new Vec3(0, 0, 0);
            for (Vec3 p : points) {
                Vec3 v = minus(p, center);
                next = plus(next, scale(v, dot(v, axis)));
            }
            if (dot(next, next) < 1e-12) return null;
            axis = unit(next);
        }
        return new Ray(eye, dot(axis, minus(center, eye)) < 0 ? scale(axis, -1) : axis);
    }

    static Optional<Answer> solve(List<Ray> rays, double maxError) {
        boolean baseline = false;
        double[][] system = new double[3][4];
        // Sum perpendicular projection matrices (I - ddᵀ) and their projected origins.
        for (int i = 0; i < rays.size(); i++) {
            Ray r = rays.get(i);
            for (int j = 0; j < i && !baseline; j++) {
                Ray other = rays.get(j);
                baseline = r.eye.distanceTo(other.eye) >= 8 && Math.abs(dot(r.direction, other.direction)) <= PARALLEL;
            }
            double[] d = {r.direction.x(), r.direction.y(), r.direction.z()};
            double[] o = {r.eye.x(), r.eye.y(), r.eye.z()};
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    double weight = (row == col ? 1 : 0) - d[row] * d[col];
                    system[row][col] += weight;
                    system[row][3] += weight * o[col];
                }
            }
        }
        if (!baseline) return Optional.empty();
        // A non-parallel pair makes the normal matrix positive definite.
        for (int k = 0; k < 3; k++) {
            double pivot = system[k][k];
            for (int c = k; c <= 3; c++) system[k][c] /= pivot;
            for (int row = 0; row < 3; row++) {
                if (row == k) continue;
                double factor = system[row][k];
                for (int c = k; c <= 3; c++) system[row][c] -= factor * system[k][c];
            }
        }
        Vec3 p = new Vec3(system[0][3], system[1][3], system[2][3]);
        if (rays.stream().anyMatch(r -> dot(minus(p, r.eye), r.direction) < 0)) return Optional.empty();
        double rms = Math.sqrt(rays.stream().mapToDouble(r -> square(r.distance(p))).average().orElseThrow());
        return rms <= maxError ? Optional.of(new Answer(clamp(p), rms)) : Optional.empty();
    }

    private static Vec3 clamp(Vec3 p) {
        return new Vec3(Math.clamp(p.x(), MIN.x(), MAX.x()), Math.clamp(p.y(), MIN.y(), MAX.y()),
                Math.clamp(p.z(), MIN.z(), MAX.z()));
    }

    private static double square(double n) { return n * n; }
    private static Vec3 unit(Vec3 v) { return scale(v, 1 / Math.sqrt(dot(v, v))); }
    private static double dot(Vec3 a, Vec3 b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }
    private static Vec3 scale(Vec3 a, double n) { return new Vec3(a.x() * n, a.y() * n, a.z() * n); }
    private static Vec3 plus(Vec3 a, Vec3 b) { return a.add(b.x(), b.y(), b.z()); }
    private static Vec3 minus(Vec3 a, Vec3 b) { return a.add(-b.x(), -b.y(), -b.z()); }
}
