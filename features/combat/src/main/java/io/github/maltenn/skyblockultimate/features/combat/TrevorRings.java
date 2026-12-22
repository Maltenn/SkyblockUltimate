package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/** Horizontal ranges inferred from chat, independent of entities. */
final class TrevorRings {
    record Circle(Vec3 center, double radius) {
        double error(Vec3 p) {
            double delta = horizontal(center, p) - radius;
            return delta * delta;
        }
    }

    private final List<Circle> circles = new ArrayList<>();
    private Double height;
    private Circle latest;

    Double height() { return height; }
    Circle latest() { return latest; }

    void level(Vec3 feet) {
        height = feet.y();
        latest = null;
    }

    boolean read(Vec3 feet, int dy, int angle) {
        if (angle <= 0 || angle > 90) return false;
        double radius = angle == 90 ? 0 : Math.abs((double) dy) / Math.tan(Math.toRadians(angle));
        if (radius > 500.0000001) return false;
        latest = new Circle(feet.add(0, dy, 0), radius);
        height = latest.center.y();
        if (circles.size() == 6) circles.removeFirst();
        circles.add(latest);
        return true;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    private double score(Vec3 point) {
        double cost = 0;
        for (Circle circle : circles) cost += circle.error(point);
        return cost;
    }

    Vec3 spot(Vec3 anchor) {
        if (circles.size() < 2) return null;
        Circle a = circles.get(circles.size() - 2);
        Circle b = circles.getLast();
        double d = horizontal(a.center, b.center);
        if (d < 1e-6) return null;
        double ux = (b.center.x() - a.center.x()) / d;
        double uz = (b.center.z() - a.center.z()) / d;
        // Project the common chord onto the centre line. For separated or nested
        // rings, bisect the gap between the two nearest edges instead.
        double along;
        if (d > a.radius + b.radius) along = (d + a.radius - b.radius) / 2;
        else if (d < Math.abs(a.radius - b.radius)) {
            along = (d + Math.copySign(a.radius + b.radius, a.radius - b.radius)) / 2;
        } else along = (d * d + a.radius * a.radius - b.radius * b.radius) / (2 * d);
        Vec3 mid = new Vec3(a.center.x() + ux * along, height, a.center.z() + uz * along);
        if (d > a.radius + b.radius || d < Math.abs(a.radius - b.radius)) return mid;
        double offset = Math.sqrt(Math.max(0, a.radius * a.radius - along * along));
        Vec3 left = mid.add(-uz * offset, 0, ux * offset);
        Vec3 right = mid.add(uz * offset, 0, -ux * offset);
        if (circles.size() > 2) {
            double diff = score(left) - score(right);
            if (Math.abs(diff) > 1e-8) return diff < 0 ? left : right;
        }
        return anchor != null && horizontal(anchor, right) < horizontal(anchor, left) ? right : left;
    }
}
