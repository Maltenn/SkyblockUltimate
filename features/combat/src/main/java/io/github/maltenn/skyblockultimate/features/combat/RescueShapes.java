package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class RescueShapes {
    private RescueShapes() {}

    static List<Shape> agent(Vec3 point, int color) {
        return List.of(new Shape.Beam(point, color), new Shape.Label(point, "Undercover Agent", color, true, true));
    }

    static List<Shape> route(RescueBook book, int ahead, int color) {
        var shapes = new ArrayList<Shape>();
        int faint = (color & 0xFFFFFF) | ((color >>> 25) << 24);
        Vec3 previous = null;
        if (book.toStart()) {
            var start = book.target().add(.5, 0, .5);
            shapes.add(new Shape.Beam(start, color));
            shapes.add(new Shape.Label(start.add(0, 2, 0), "Start", color, true, true));
        }
        for (int n = book.stop(); n > 0 && n <= Math.min(book.stop() + ahead, book.stops().size()); n++) {
            var p = book.stops().get(n - 1);
            var box = Box.block((int) p.x(), (int) p.y(), (int) p.z());
            shapes.add(new Shape.Outline(box, previous == null ? color : faint, true, false));
            if (previous == null && !book.toStart()) shapes.add(new Shape.Label(box.center().add(0, 1, 0),
                    Integer.toString(n), color, false, true));
            if (previous != null) shapes.add(new Shape.Line(previous, box.center(), faint, false));
            previous = box.center();
        }
        return List.copyOf(shapes);
    }
}
