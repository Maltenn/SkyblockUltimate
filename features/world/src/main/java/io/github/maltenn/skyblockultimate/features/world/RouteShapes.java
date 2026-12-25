package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.List;

final class RouteShapes {
    record Style(int target, int aheadColor, int behindColor, int ahead, boolean behind, boolean beam,
                 boolean line, boolean aimLine, boolean sneakAim, boolean reverse) {}

    private RouteShapes() {}

    private static Shape outline(Waypoint w, int color) {
        return new Shape.Outline(Box.block(w.x(), w.y(), w.z()), color, true, true);
    }

    private static Shape label(Waypoint w, String text, int color) {
        return new Shape.Label(w.center().add(0, 1.5, 0), text, color, true, true);
    }

    static List<Shape> active(RouteBook.Route route, RouteWalker walker, Style style) {
        var stops = route.stops();
        Waypoint last = walker.behind() < 0 ? null : stops.get(walker.behind()).waypoint();
        if (walker.finished()) return List.of(label(last, route.name() + " done", style.behindColor()));

        List<Shape> shapes = new ArrayList<>();
        var stop = stops.get(walker.target());
        Waypoint target = stop.waypoint();
        shapes.add(outline(target, style.target()));
        if (style.beam()) shapes.add(new Shape.Beam(target.center().add(0, 0.5, 0), style.target()));
        shapes.add(label(target, stop.number() + " · " + route.name(), style.target()));
        if (last != null && last != target) {
            if (style.behind()) shapes.add(outline(last, style.behindColor()));
            if (style.line()) shapes.add(new Shape.Line(last.center(), target.center(), style.target(), true));
        }
        Waypoint previous = target;
        for (int n = 1; n <= style.ahead(); n++) {
            int index = walker.ahead(n);
            if (index < 0 || index == walker.behind()) break;
            var next = stops.get(index);
            Waypoint w = next.waypoint();
            shapes.add(outline(w, style.aheadColor()));
            shapes.add(label(w, Integer.toString(next.number()), style.aheadColor()));
            if (style.line()) shapes.add(new Shape.Line(previous.center(), w.center(), style.aheadColor(), true));
            previous = w;
        }
        if (style.aimLine() && walker.ahead(1) >= 0) {
            var eye = eye(target, style.sneakAim());
            shapes.add(new Shape.Line(eye, stops.get(walker.ahead(1)).waypoint().center(), style.aheadColor(), true));
        }
        return shapes;
    }

    /** The eyes of a player at this stop. */
    static Vec3 eye(Waypoint stop, boolean sneaking) {
        return stop.center().add(0, (sneaking ? 1.27 : 1.62) - 0.5, 0);
    }

    static List<Shape> starts(List<RouteBook.Route> inactive, Style style) {
        List<Shape> shapes = new ArrayList<>();
        for (var route : inactive) {
            var stops = route.stops();
            var first = (style.reverse() ? stops.getLast() : stops.getFirst()).waypoint();
            shapes.add(outline(first, style.aheadColor()));
            shapes.add(label(first, route.name() + " · start · " + stops.size() + " stops", style.aheadColor()));
        }
        return shapes;
    }
}
