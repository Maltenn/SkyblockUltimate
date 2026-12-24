package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.List;

final class MirrorShapes {
    record Style(int target, int aheadColor, int ahead, boolean line, boolean shortcuts) {}

    private MirrorShapes() {}

    private static Shape outline(MirrorWay way, Waypoint point, int color) {
        return new Shape.Outline(way.box(point), color, true, false);
    }

    private static Shape label(MirrorWay way, Waypoint point, String text, int color) {
        return new Shape.Label(way.middle(point).add(0, 1.5, 0), text, color, false, true);
    }

    /** The route with room to jump around it. */
    static Box bounds(RouteBook.Route route) {
        double x = Double.POSITIVE_INFINITY, y = x, z = x, a = -x, b = -x, c = -x;
        for (var stop : route.stops()) {
            var p = stop.waypoint();
            x = Math.min(x, p.x());
            y = Math.min(y, p.y());
            z = Math.min(z, p.z());
            a = Math.max(a, p.x() + 1);
            b = Math.max(b, p.y() + 1);
            c = Math.max(c, p.z() + 1);
        }
        return new Box(new Vec3(x, y, z), new Vec3(a, b, c)).grow(8);
    }

    static List<Shape> start(MirrorWay way, Style style) {
        var first = way.route().stops().getFirst().waypoint();
        return List.of(outline(way, first, style.target()),
                label(way, first, way.route().name() + " start", style.target()));
    }

    static List<Shape> active(MirrorWay way, RouteWalker walker, Style style) {
        var stops = way.route().stops();
        if (walker.finished())
            return List.of(label(way, stops.getLast().waypoint(), way.route().name() + " done", style.target()));
        var target = stops.get(walker.target());
        var previous = target.waypoint();
        var shapes = new ArrayList<Shape>();
        shapes.add(outline(way, previous, style.target()));
        shapes.add(label(way, previous, target.number() + "/" + stops.size(), style.target()));
        for (int n = 1; n <= style.ahead(); n++) {
            int index = walker.ahead(n);
            if (index < 0) break;
            var next = stops.get(index).waypoint();
            shapes.add(outline(way, next, style.aheadColor()));
            if (style.line()) shapes.add(new Shape.Line(way.middle(previous).add(0, .55, 0),
                    way.middle(next).add(0, .55, 0), style.aheadColor(), false));
            previous = next;
        }
        // Only from the platform you are on, and only while the normal way goes on from there.
        var shortcut = style.shortcuts() && walker.target() == walker.behind() + 1
                ? way.layout().shortcuts().get(walker.behind() + 1) : null;
        if (shortcut != null) {
            var landing = stops.get(shortcut - 1).waypoint();
            shapes.add(outline(way, landing, style.aheadColor()));
            shapes.add(label(way, landing, "Shortcut", style.aheadColor()));
        }
        return List.copyOf(shapes);
    }
}
