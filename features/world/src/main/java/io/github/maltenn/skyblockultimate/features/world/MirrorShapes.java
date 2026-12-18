package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.List;

final class MirrorShapes {
    record Style(int target, int aheadColor, int ahead, boolean line) {}

    private MirrorShapes() {}

    private static Shape outline(Waypoint point, int color) {
        return new Shape.Outline(Box.block(point.x(), point.y(), point.z()), color, true, false);
    }

    private static Shape label(Waypoint point, String text, Style style) {
        return new Shape.Label(point.center().add(0, 1.5, 0), text, style.target(), false, true);
    }

    static List<Shape> start(RouteBook.Route route, Style style) {
        var first = route.stops().getFirst().waypoint();
        return List.of(outline(first, style.target()), label(first, route.name() + " start", style));
    }

    static List<Shape> active(RouteBook.Route route, RouteWalker walker, Style style) {
        var stops = route.stops();
        if (walker.finished()) return List.of(label(stops.getLast().waypoint(), route.name() + " done", style));
        var target = stops.get(walker.target());
        var previous = target.waypoint();
        var shapes = new ArrayList<Shape>();
        shapes.add(outline(previous, style.target()));
        shapes.add(label(previous, target.number() + "/" + stops.size(), style));
        for (int n = 1; n <= style.ahead(); n++) {
            int index = walker.ahead(n);
            if (index < 0) break;
            var next = stops.get(index).waypoint();
            shapes.add(outline(next, style.aheadColor()));
            if (style.line()) shapes.add(new Shape.Line(previous.center().add(0, .55, 0),
                    next.center().add(0, .55, 0), style.aheadColor(), false));
            previous = next;
        }
        return List.copyOf(shapes);
    }
}
