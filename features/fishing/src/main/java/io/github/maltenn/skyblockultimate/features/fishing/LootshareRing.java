package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class LootshareRing {
    private LootshareRing() {}

    static List<Shape.Line> ring(Vec3 centre, double radius, int segments, int argb) {
        List<Shape.Line> lines = new ArrayList<>();
        Vec3 start = centre.add(radius, .05, 0);
        Vec3 from = start;
        for (int i = 1; i <= segments; i++) {
            double angle = Math.TAU * i / segments;
            Vec3 to = i == segments ? start : centre.add(radius * Math.cos(angle), .05, radius * Math.sin(angle));
            lines.add(new Shape.Line(from, to, argb, false));
            from = to;
        }
        return List.copyOf(lines);
    }

    static Vec3 edgePoint(Vec3 centre, Vec3 player, double radius) {
        double angle = Math.atan2(player.z() - centre.z(), player.x() - centre.x());
        return centre.add(radius * Math.cos(angle), .05, radius * Math.sin(angle));
    }
}
