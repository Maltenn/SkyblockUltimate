package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

record AxeFlight(List<Vec3> points, List<Vec3> blocks) {
    // Starting estimates from Skysoft ThrowingAxeHelper.kt (LGPL-3.0), pending live measurement.
    static final double SPEED = 1.2, GRAVITY = .008;

    static Vec3 direction(Look look) {
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    /** The blocks of {@link #trace}, without the points: the aim asks every other tick. */
    static List<Vec3> blocks(Vec3 eye, Vec3 direction, double range) {
        var cells = new ArrayList<Vec3>();
        for (double t = 0; t <= 2 * range / SPEED; t += .25) {
            double d = SPEED * t;
            double drop = GRAVITY * t * Math.max(0, t - 1) / 2;
            double x = eye.x() + direction.x() * d, y = eye.y() + (direction.y() * d - drop),
                    z = eye.z() + direction.z() * d;
            double dx = x - eye.x(), dy = y - eye.y(), dz = z - eye.z();
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) > range || eye.y() - y > 8) break;
            double cx = Math.floor(x), cy = Math.floor(y), cz = Math.floor(z);
            if (!passed(cells, cx, cy, cz)) cells.add(new Vec3(cx, cy, cz));
        }
        return cells;
    }

    /** The axe never turns back sideways, so it can only meet a block again within the same column. */
    private static boolean passed(List<Vec3> cells, double x, double y, double z) {
        for (int i = cells.size() - 1; i >= 0; i--) {
            var cell = cells.get(i);
            if (cell.x() != x || cell.z() != z) return false;
            if (cell.y() == y) return true;
        }
        return false;
    }

    static AxeFlight trace(Vec3 eye, Vec3 direction, double range) {
        var samples = new ArrayList<Vec3>();
        var cells = new LinkedHashSet<Vec3>();
        for (double t = 0; t <= 2 * range / SPEED; t += .25) {
            double d = SPEED * t;
            double drop = GRAVITY * t * Math.max(0, t - 1) / 2;
            Vec3 p = eye.add(direction.x() * d, direction.y() * d - drop, direction.z() * d);
            if (p.distanceTo(eye) > range || eye.y() - p.y() > 8) break;
            samples.add(p);
            cells.add(new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z())));
        }
        return new AxeFlight(List.copyOf(samples), List.copyOf(cells));
    }
}
