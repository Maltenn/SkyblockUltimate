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
