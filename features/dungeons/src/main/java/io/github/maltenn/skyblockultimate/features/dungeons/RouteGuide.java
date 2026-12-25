package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The rest of a way to a secret: solid where the player walked it before, dashed where it was worked out. Blocks in front
 * hide it, but for a mere direction.
 */
final class RouteGuide {
    private static final double LIFT = .6, JOIN = 2.5;
    private static final int AHEAD = 4;
    /** Dashes in blocks, and how many are drawn. */
    private static final double DASH = 2, OPEN = .5;
    private static final int DASHES = 40;
    private RoomWay way;
    private String number = "";
    private Vec3 feet;
    private int at;
    private List<Shape> drawn = List.of();
    /** The lines of each stretch of the way, by the point it ends at, once they were needed. */
    private List<List<Shape>> parts = List.of();

    /** @param number which secret of the room this is, like "2/5" */
    List<Shape> draw(RoomWay way, String number, Vec3 feet) {
        if (way == this.way && number.equals(this.number) && feet.distanceTo(this.feet) < .05) return drawn;
        boolean fresh = way != this.way;
        this.way = way;
        this.number = number;
        this.feet = feet;
        return drawn = List.copyOf(shapes(fresh));
    }

    private List<Shape> shapes(boolean fresh) {
        var goal = way.goal();
        var points = way.points();
        int color = RoomMarkLook.kindColor(goal.kind());
        var out = new ArrayList<Shape>();
        out.add(new Shape.Outline(new Box(goal.block(), goal.block().add(1, 1, 1)), color, false, false));
        out.add(new Shape.Label(goal.centre().add(0, 1.1, 0), (points.isEmpty() ? "" : number + " ") + RoomMark.kindName(goal.kind()),
                color, points.isEmpty(), true));
        if (points.isEmpty()) {
            // Only the direction, like the way to another room.
            out.add(new Shape.Line(feet.add(0, 1, 0), goal.centre(), faint(color), true));
            return out;
        }

        // Stay with the part ahead: a way may cross itself.
        if (fresh) {
            at = 0;
            parts = new ArrayList<>(Collections.nCopies(points.size(), null));
        }
        var spot = fresh ? null : way.nearest(feet, at, at + AHEAD);
        if (spot == null || spot.off() > RoomWay.ON) spot = way.nearest(feet, 0, points.size());
        at = spot.index();
        Vec3 from = spot.point().add(0, LIFT, 0);
        if (spot.off() > JOIN) out.add(new Shape.Line(feet.add(0, LIFT, 0), from, faint(color), false));
        boolean named = false;
        for (int i = at + 1; i < points.size(); i++) {
            Vec3 to = points.get(i).add(0, LIFT, 0);
            if (way.onFoot(i)) {
                // Dashes stay where they are in the world: the stretch the player is on only loses what lies behind.
                List<Shape> part = parts.get(i);
                if (part == null) {
                    ground(points.get(i - 1).add(0, LIFT, 0), to, color, part = new ArrayList<>());
                    parts.set(i, part);
                }
                if (i == at + 1) part = ahead(part, from, to, color);
                for (int k = 0; k < part.size() && (way.walked() || out.size() < DASHES); k++) out.add(part.get(k));
            } else {
                out.add(new Shape.Line(from, to, faint(color), false));
                Vec3 land = points.get(i);
                int tint = RoomMarkLook.kindColor(RoomMark.WARP);
                out.add(new Shape.Outline(new Box(land.add(-.4, .01, -.4), land.add(.4, .06, .4)), named ? faint(tint) : tint, true, false));
                // Only the next one has a name, so that a chain of them stays readable.
                if (!named) out.add(new Shape.Label(land.add(0, 1.2, 0), way.kinds().get(i).equals(RoomRoute.PEARL) ? "Pearl"
                        : points.get(i - 1).distanceTo(land) > RouteRecorder.REACH + 1 ? "Etherwarp" : "Warp", tint, false, true));
                named = true;
            }
            from = to;
        }
        if (way.arrives()) out.add(new Shape.Line(from, goal.centre(), color, false));
        else out.add(new Shape.Line(from, goal.centre(), faint(color), true));
        return out;
    }

    private void ground(Vec3 from, Vec3 to, int color, List<Shape> out) {
        if (way.walked()) {
            out.add(new Shape.Line(from, to, color, false));
            return;
        }
        double length = from.distanceTo(to);
        int parts = Math.max(1, (int) Math.round(length / DASH));
        for (int i = 0; i < parts; i++) {
            double open = OPEN / 2 / Math.max(length, OPEN * 2);
            out.add(new Shape.Line(between(from, to, i / (double) parts + open), between(from, to, (i + 1) / (double) parts - open), color, false));
        }
    }

    private static List<Shape> ahead(List<Shape> part, Vec3 from, Vec3 to, int color) {
        double left = from.distanceTo(to);
        var rest = new ArrayList<Shape>();
        for (var shape : part) {
            var line = (Shape.Line) shape;
            if (line.to().distanceTo(to) >= left) continue;
            rest.add(line.from().distanceTo(to) > left ? new Shape.Line(from, line.to(), color, false) : line);
        }
        return rest;
    }

    private static Vec3 between(Vec3 a, Vec3 b, double t) {
        return a.add((b.x() - a.x()) * t, (b.y() - a.y()) * t, (b.z() - a.z()) * t);
    }

    private static int faint(int argb) { return (argb >>> 24) / 3 << 24 | argb & 0xffffff; }
}
