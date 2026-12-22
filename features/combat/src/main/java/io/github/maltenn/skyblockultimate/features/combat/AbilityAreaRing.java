package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class AbilityAreaRing {
    private final Vec3[] offsets = new Vec3[48];
    final double radius;

    AbilityAreaRing(double radius) {
        this.radius = radius;
        for (int i = 0; i < offsets.length; i++) {
            double angle = Math.TAU * i / offsets.length;
            offsets[i] = new Vec3(radius * Math.cos(angle), .1, radius * Math.sin(angle));
        }
    }

    /** The disc and the sphere are one shape each, so following you costs less than the ring does. */
    List<Shape> shapes(Vec3 centre, int color, String style) {
        return switch (style) {
            case "disc" -> List.of(new Shape.Round(centre.add(0, .1, 0), radius, color, false));
            case "sphere" -> List.of(new Shape.Round(centre, radius, color, true));
            default -> lines(centre, color);
        };
    }

    List<Shape> lines(Vec3 centre, int color) {
        var result = new ArrayList<Shape>(offsets.length);
        Vec3 previous = centre.add(radius, .1, 0);
        for (int i = 1; i <= offsets.length; i++) {
            var offset = offsets[i % offsets.length];
            var next = centre.add(offset.x(), offset.y(), offset.z());
            result.add(new Shape.Line(previous, next, color, false));
            previous = next;
        }
        return result;
    }

    long count(Vec3 centre, double height, List<Mob> mobs) {
        long inside = 0;
        for (var mob : mobs) {
            var box = mob.box().orElse(null);
            var min = box == null ? mob.position() : box.min();
            var max = box == null ? mob.position() : box.max();
            if (gap(centre.y(), min.y(), max.y()) > height) continue;
            double dx = gap(centre.x(), min.x(), max.x());
            double dz = gap(centre.z(), min.z(), max.z());
            if (dx * dx + dz * dz <= radius * radius) inside++;
        }
        return inside;
    }

    private static double gap(double point, double min, double max) {
        return Math.max(0, Math.max(min - point, point - max));
    }
}
