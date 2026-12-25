package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class ControlGuide {
    private int hits, samples;
    String line;

    // Intersect the current eye ray with three slabs, clipped to the first visible block.
    static boolean intersects(Vec3 eye, Look look, Box box, double reach) {
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        double[] ray = {-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)};
        double[] lo = {box.min().x() - eye.x(), box.min().y() - eye.y(), box.min().z() - eye.z()};
        double[] hi = {box.max().x() - eye.x(), box.max().y() - eye.y(), box.max().z() - eye.z()};
        double near = 0;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(ray[i]) < 1e-9) {
                if (lo[i] > 0 || hi[i] < 0) return false;
                continue;
            }
            double a = lo[i] / ray[i], b = hi[i] / ray[i];
            near = Math.max(near, Math.min(a, b));
            reach = Math.min(reach, Math.max(a, b));
        }
        return near <= reach;
    }

    /** What only the colour says. */
    List<Shape.Label> words = List.of();

    List<Shape> shapes(List<BodySeen> bodies, Vec3 feet, Look look, Optional<Vec3> obstruction) {
        Vec3 eye = feet.add(0, 1.62, 0);
        words = List.of();
        for (var body : bodies) {
            if (!body.type().equals(DojoTest.TARGET)) continue;
            var top = body.box().max();
            var min = body.box().min();
            var head = new Box(new Vec3(min.x(), top.y() - .55, min.z()), top);
            boolean on = intersects(eye, look, head, obstruction.map(eye::distanceTo).orElse(48.0));
            if (on) hits++;
            samples++;
            line = "On target " + Math.round(100.0 * hits / samples) + "%";
            words = on ? List.of(Shape.Label.over(head, "On target", 0xff52eb77)) : List.of();
            return List.of(new Shape.Outline(head, on ? 0xff52eb77 : 0xffaaaaaa, false, false));
        }
        return List.of();
    }
}
