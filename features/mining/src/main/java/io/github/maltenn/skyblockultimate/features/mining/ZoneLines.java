package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.ZoneMap.Border;
import java.util.ArrayList;
import java.util.List;

final class ZoneLines {
    private ZoneLines() {}

    record Patch(ZoneMap.Rect rect, double u, double v, int step, double offset) {}
    record Key(HollowsZone here, long version, long settings, List<Patch> patches) {}

    static int step(double distance, long range) {
        return distance > range ? 0 : Math.min(4, 1 + (int) ((range - distance) * 4 / range));
    }

    static Key key(Vec3 feet, HollowsZone here, long version, long settings, List<Border> borders, long range) {
        List<Patch> patches = new ArrayList<>();
        for (Border b : borders) {
            int alpha = step(b.distance(), b.horizontal() ? Math.min(range, 12) : range);
            if (alpha == 0) continue;
            var rect = b.rect();
            double u = Math.round(rect.u(b.point()) / 4) * 4;
            double v = Math.round(rect.v(b.point()) / 4) * 4;
            patches.add(new Patch(rect, u, v, alpha, rect.normal(feet) < rect.plane() ? -.05 : .05));
        }
        return new Key(here, version, settings, List.copyOf(patches));
    }

    static List<Shape> draw(Key key, boolean labels) {
        List<Shape> shapes = new ArrayList<>();
        for (Patch p : key.patches) {
            var b = p.rect;
            var cut = b.corner();
            int height = b.horizontal() ? 16 : 8;
            double u0 = Math.max(b.minU(), p.u - 16), u1 = Math.min(b.maxU(), p.u + 16);
            double v0 = Math.max(b.minV(), p.v - height), v1 = Math.min(b.maxV(), p.v + height);
            int color = (b.zone().argb & 0xffffff) | (p.step * 56 << 24);
            if (labels && shapes.size() < 96) {
                Vec3 point = b.nearest(p.u, p.v);
                shapes.add(new Shape.Label(point.add(0, 1.6, 0), b.zone().label, color, false, false));
            }
            for (double u = Math.ceil(u0 / 4) * 4; u <= u1 && shapes.size() < 96; u += 4) {
                double from = v0, to = v1;
                if (cut != null && cut.cutsX(u)) {
                    if (cut.north()) to = Math.min(to, cut.z());
                    else from = Math.max(from, cut.z());
                }
                if (from < to) shapes.add(new Shape.Line(b.at(u, from, p.offset), b.at(u, to, p.offset), color, false));
            }
            for (double v = Math.ceil(v0 / 4) * 4; v <= v1 && shapes.size() < 96; v += 4) {
                double from = u0, to = u1;
                if (cut != null && cut.cutsZ(v)) {
                    if (cut.west()) to = Math.min(to, cut.x());
                    else from = Math.max(from, cut.x());
                }
                if (from < to) shapes.add(new Shape.Line(b.at(from, v, p.offset), b.at(to, v, p.offset), color, false));
            }
        }
        return List.copyOf(shapes);
    }
}
