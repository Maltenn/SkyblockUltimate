package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;

final class TrevorShapes {
    private TrevorShapes() {}

    record Target(int id, String species, Vec3 position, Box box) {}

    static List<Shape> animal(Target animal, String rarity, int color) {
        Box box = animal.box();
        Vec3 center = box.center();
        return List.of(new Shape.Outline(box, color, false, false),
                new Shape.Label(new Vec3(center.x(), box.max().y() + .3, center.z()),
                        rarity + " " + animal.species(), color, false, true));
    }

    static List<Shape> guide(Settings settings, String zone, Vec3 anchor, TrevorRings.Circle ring, Vec3 spot) {
        var shapes = new ArrayList<Shape>();
        int color = ColorCode.of(settings.get(Trevor.COLOR), Trevor.COLOR);
        if (anchor != null && settings.get(Trevor.ZONE)) mark(shapes, zone, anchor, color);
        if (spot != null && settings.get(Trevor.SPOT)) mark(shapes, "Likely spot", spot, color);
        if (ring != null && ring.radius() > 0 && settings.get(Trevor.RINGS)) {
            Vec3 first = ring.center().add(ring.radius(), 0, 0);
            Vec3 from = first;
            for (int i = 1; i <= 48; i++) {
                double angle = i * Math.PI / 24;
                Vec3 to = i == 48 ? first : ring.center().add(Math.cos(angle) * ring.radius(), 0,
                        Math.sin(angle) * ring.radius());
                shapes.add(new Shape.Line(from, to, color, true));
                from = to;
            }
        }
        return shapes;
    }

    private static void mark(List<Shape> shapes, String text, Vec3 at, int color) {
        shapes.add(new Shape.Beam(at, color));
        shapes.add(new Shape.Label(at, text, color, true, true));
    }
}
