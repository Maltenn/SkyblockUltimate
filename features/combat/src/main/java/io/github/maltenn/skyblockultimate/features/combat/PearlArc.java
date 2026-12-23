package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/** Legacy vanilla tick order, without spread, collisions or server corrections. Unverified on Hypixel. */
final class PearlArc {
    private static final double SPEED = 1.5, DRAG = .99, GRAVITY = .03, BELOW_EYE = .1;
    private static final int LIMIT = 400;

    enum Arc { HIGH, LOW }
    record Throw(double yaw, double pitch, double ticks, Vec3 direction) {}
    record Landing(Vec3 point, double ticks) {}

    private PearlArc() {}

    static double bearing(Vec3 eye, Vec3 target) {
        double yaw = Math.toDegrees(Math.atan2(eye.x() - target.x(), target.z() - eye.z()));
        return yaw == 180 ? -180 : yaw;
    }

    static Vec3 direction(double yaw, double pitch) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    static Optional<Throw> solve(Vec3 eye, Vec3 target, Arc arc) {
        double range = Math.hypot(target.x() - eye.x(), target.z() - eye.z());
        double rise = target.y() - eye.y() + BELOW_EYE;
        double reach = SPEED * (1 - Math.pow(DRAG, LIMIT)) / (1 - DRAG);
        if (range < 1e-6 || range >= reach) return Optional.empty();

        // Only search elevations that can reach the target's horizontal plane in time.
        double bound = Math.acos(range / reach);
        double left = 0, right = bound;
        for (int i = 0; i < 26; i++) {
            double a = (2 * left + right) / 3, b = (left + 2 * right) / 3;
            if (cross(range, a, false) < cross(range, b, false)) left = a;
            else right = b;
        }
        double peak = (left + right) / 2;
        if (cross(range, peak, false) < rise) return Optional.empty();
        double inside = peak, outside = arc == Arc.HIGH ? bound : -bound;
        for (int i = 0; i < 38; i++) {
            double mid = (inside + outside) / 2;
            if (cross(range, mid, false) >= rise) inside = mid;
            else outside = mid;
        }
        if (Math.abs(cross(range, inside, false) - rise) > .02) return Optional.empty();
        double yaw = bearing(eye, target), pitch = -Math.toDegrees(inside);
        return Optional.of(new Throw(yaw, pitch, cross(range, inside, true), direction(yaw, pitch)));
    }

    /** The height above the start when the throw has come {@code range} far, or how many ticks that takes. */
    private static double cross(double range, double angle, boolean ticks) {
        double x = 0, y = 0, vx = SPEED * Math.cos(angle), vy = SPEED * Math.sin(angle);
        for (int tick = 0; tick < LIMIT; tick++) {
            if (x + vx >= range) {
                double fraction = (range - x) / vx;
                return ticks ? tick + fraction : y + fraction * vy;
            }
            x += vx;
            y += vy;
            vx *= DRAG;
            vy = vy * DRAG - GRAVITY;
        }
        return ticks ? LIMIT : Double.NEGATIVE_INFINITY;
    }

    static Optional<Landing> land(Vec3 eye, Vec3 direction, double height) {
        double x = eye.x(), y = eye.y() - BELOW_EYE, z = eye.z();
        double vx = direction.x() * SPEED, vy = direction.y() * SPEED, vz = direction.z() * SPEED;
        for (int tick = 0; tick < LIMIT; tick++) {
            if (vy < 0 && y >= height && y + vy <= height) {
                double fraction = (height - y) / vy;
                return Optional.of(new Landing(new Vec3(x + fraction * vx, height, z + fraction * vz),
                        tick + fraction));
            }
            x += vx;
            y += vy;
            z += vz;
            vx *= DRAG;
            vz *= DRAG;
            vy = vy * DRAG - GRAVITY;
        }
        return Optional.empty();
    }
}
