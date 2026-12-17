package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class TrailSolver {
    record Guess(Vec3 point, String plot, boolean plotOnly, double error) {}

    private final List<Vec3> points = new ArrayList<>();
    private Vec3 origin;
    private long last;

    boolean ended(long now) {
        return !points.isEmpty() && now - last >= 400;
    }

    /** True only on the first accepted particle of a new trail. */
    boolean accept(ParticleSeen event, Vec3 player) {
        Vec3 p = event.position();
        boolean start = points.isEmpty();
        if (start) {
            if (p.distanceTo(player) > 4) return false;
            origin = player;
        } else if (event.atMillis() < last || p.distanceTo(points.getLast()) > 3 || points.size() >= 512) {
            return false;
        }
        points.add(p);
        last = event.atMillis();
        return start;
    }

    Optional<Guess> finish(PlotGrid grid, Set<String> infested, List<Vec3> pests) {
        Optional<Guess> guess = solve(grid, infested);
        points.clear();
        return guess.map(g -> pests.stream().filter(p -> p.distanceTo(g.point) <= 6)
                .min(Comparator.comparingDouble(g.point::distanceTo))
                .map(p -> new Guess(p, grid.plotAt(p.x(), p.z()).filter(infested::contains).orElse(g.plot),
                        false, g.error)).orElse(g));
    }

    private Optional<Guess> solve(PlotGrid grid, Set<String> infested) {
        if (points.size() < 2) return Optional.empty();
        Vec3 end = points.getLast();
        // Orthogonal least squares in the horizontal plane. Orient the principal axis by travel.
        double x = points.stream().mapToDouble(Vec3::x).average().orElseThrow();
        double z = points.stream().mapToDouble(Vec3::z).average().orElseThrow();
        double xx = 0, xz = 0, zz = 0;
        for (Vec3 p : points) {
            xx += (p.x() - x) * (p.x() - x);
            xz += (p.x() - x) * (p.z() - z);
            zz += (p.z() - z) * (p.z() - z);
        }
        if (xx + zz < 1e-8) return Optional.empty();
        double angle = 0.5 * Math.atan2(2 * xz, xx - zz);
        double dx = Math.cos(angle), dz = Math.sin(angle);
        if ((end.x() - points.getFirst().x()) * dx + (end.z() - points.getFirst().z()) * dz < 0) {
            dx = -dx;
            dz = -dz;
        }
        double error = 0;
        for (Vec3 p : points) error += Math.abs((p.x() - x) * dz - (p.z() - z) * dx);
        error /= points.size();
        if (end.distanceTo(origin) >= 8) {
            String plot = grid.plotAt(end.x(), end.z()).orElse("");
            return plot.isEmpty() ? Optional.empty() : Optional.of(new Guess(end, plot, false, error));
        }

        // Intersect each cell's x and z intervals along the ray, including axis-aligned trails.
        String best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (String plot : infested) {
            if (grid.cell(plot).isEmpty()) continue;
            var box = grid.box(plot, end.y(), 0);
            double entry = Math.max(0, Math.max(enter(end.x(), dx, box.min().x(), box.max().x()),
                    enter(end.z(), dz, box.min().z(), box.max().z())));
            double exit = Math.min(-enter(end.x(), -dx, box.min().x(), box.max().x()),
                    -enter(end.z(), -dz, box.min().z(), box.max().z()));
            if (entry < exit && entry <= 300 && entry < nearest) {
                nearest = entry;
                best = plot;
            }
        }
        return best == null ? Optional.empty() : Optional.of(new Guess(grid.centre(best, end.y()), best, true, error));
    }

    private static double enter(double p, double direction, double min, double max) {
        if (Math.abs(direction) < 1e-10) {
            return p >= min && p < max ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        }
        return ((direction > 0 ? min : max) - p) / direction;
    }
}
