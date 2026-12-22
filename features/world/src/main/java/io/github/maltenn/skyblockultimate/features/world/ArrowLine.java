package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.ArrayList;
import java.util.List;

/** Block centres differ by integer vectors. Walk the shortest usable projection. */
final class ArrowLine {
    private ArrowLine() {}

    static List<Fit> candidates(ArrowShape.Ray ray) {
        Vec3 o = ray.origin(), d = ray.direction();
        if (!HubBounds.contains(block(o))) return List.of();
        double exit = HubBounds.exit(o, d);
        double axis = Double.POSITIVE_INFINITY;
        for (double v : new double[]{Math.abs(d.x()), Math.abs(d.y()), Math.abs(d.z())})
            if (v * exit >= 1) axis = Math.min(axis, v);
        if (!Double.isFinite(axis)) return List.of();
        var result = new ArrayList<Fit>();
        for (int k = 1; k <= axis * exit; k++) {
            double t = k / axis;
            int distance = (int) Math.floor(t + 1e-9);
            if (distance > ray.band().max) break;
            if (distance < ray.band().min) continue;
            Fit b = block(o.add(t * d.x(), t * d.y(), t * d.z()));
            if (!HubBounds.contains(b)) continue;
            double x = b.x() + .5 - o.x(), y = b.y() + .5 - o.y(), z = b.z() + .5 - o.z();
            double projection = x * d.x() + y * d.y() + z * d.z();
            x -= projection * d.x();
            y -= projection * d.y();
            z -= projection * d.z();
            if (x*x + y*y + z*z <= t*t * 1e-10) result.add(b);
        }
        return result;
    }

    private static Fit block(Vec3 point) {
        return new Fit((int) Math.floor(point.x()), (int) Math.floor(point.y()), (int) Math.floor(point.z()));
    }
}
