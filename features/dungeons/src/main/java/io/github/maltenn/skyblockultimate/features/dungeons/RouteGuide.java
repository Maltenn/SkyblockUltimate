package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The stretch of a route up to the next open secret. Blocks in front hide it, but for a mere direction. */
final class RouteGuide {
    private static final double LIFT = .6, ON_WAY = 4;
    private static final int AHEAD = 4;
    private RoomRoute route;
    private int next = -1, at;

    /** Of the last drawing. */
    RoomRoute.Step target() { return route.steps().get(next); }

    /** @param last the secret of this route taken last, -1 for none */
    List<Shape> draw(RoomRoute route, RoomFrame frame, Vec3 feet, Set<Integer> taken, int last) {
        int target = route.next(taken, last);
        if (target < 0) return List.of();
        boolean fresh = route != this.route || target != next;
        this.route = route;
        next = target;
        int begin = target;
        while (begin > 0 && !route.steps().get(begin - 1).secret()) begin--;
        var way = new ArrayList<Vec3>();
        for (int i = begin; i < target; i++) way.add(frame.toWorld(route.steps().get(i).position()).add(.5, 0, .5));
        var secret = route.steps().get(target);
        Vec3 block = frame.toWorld(secret.position()), centre = block.add(.5, .5, .5);
        int color = RoomMarkLook.kindColor(secret.kind());
        var out = new ArrayList<Shape>();
        out.add(new Shape.Outline(new Box(block, block.add(1, 1, 1)), color, false, false));
        out.add(new Shape.Label(centre.add(0, 1.1, 0), (way.isEmpty() ? "" : number(route, target) + " ") + RoomMark.kindName(secret.kind()), color,
                way.isEmpty(), true));
        if (way.isEmpty()) {
            // Nobody walked there yet: only the direction, like the way to another room.
            out.add(new Shape.Line(feet.add(0, 1, 0), centre, faint(color), true));
            return List.copyOf(out);
        }

        // Stay with the part ahead: a way may cross itself.
        if (fresh) at = 0;
        var spot = fresh ? null : nearest(route, begin, way, feet, at, Math.min(way.size(), at + AHEAD));
        if (spot == null || spot.point.distanceTo(feet) > ON_WAY) spot = nearest(route, begin, way, feet, 0, way.size());
        at = spot.index;
        Vec3 from = spot.point.add(0, LIFT, 0);
        if (spot.point.distanceTo(feet) > 2.5) out.add(new Shape.Line(feet.add(0, LIFT, 0), from, faint(color), false));
        // Right after a secret the way may begin with a warp.
        String first = route.steps().get(begin).kind();
        if (!first.equals(RoomRoute.WALK) && spot.point.equals(way.getFirst()) && spot.point.distanceTo(feet) > 2.5) land(out, spot.point, first);
        for (int i = at + 1; i < way.size(); i++) {
            Vec3 to = way.get(i).add(0, LIFT, 0);
            String kind = route.steps().get(begin + i).kind();
            boolean walk = kind.equals(RoomRoute.WALK);
            out.add(new Shape.Line(from, to, walk ? color : faint(color), false));
            if (!walk) land(out, way.get(i), kind);
            from = to;
        }
        out.add(new Shape.Line(from, centre, color, false));
        return List.copyOf(out);
    }

    private static void land(List<Shape> out, Vec3 land, String kind) {
        int tint = RoomMarkLook.kindColor(RoomMark.WARP);
        out.add(new Shape.Outline(new Box(land.add(-.4, .01, -.4), land.add(.4, .06, .4)), tint, true, false));
        out.add(new Shape.Label(land.add(0, 1.2, 0), kind.equals(RoomRoute.WARP) ? "Warp" : "Pearl", tint, false, true));
    }

    /** "2/5": which secret of the route this is. */
    private static String number(RoomRoute route, int target) {
        long at = route.steps().subList(0, target + 1).stream().filter(RoomRoute.Step::secret).count();
        return at + "/" + route.secrets();
    }

    /** @param index the point of the way that this one lies at or after */
    private record Spot(int index, Vec3 point) {}

    private static Spot nearest(RoomRoute route, int begin, List<Vec3> way, Vec3 feet, int from, int to) {
        Spot best = null;
        for (int i = from; i < to; i++) {
            boolean walk = i + 1 < way.size() && route.steps().get(begin + i + 1).kind().equals(RoomRoute.WALK);
            Vec3 point = walk ? closest(way.get(i), way.get(i + 1), feet) : way.get(i);
            if (best == null || point.distanceTo(feet) < best.point.distanceTo(feet)) best = new Spot(i, point);
        }
        return best;
    }

    /** The point of a straight stretch that is closest to p. */
    static Vec3 closest(Vec3 a, Vec3 b, Vec3 p) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z(), length = x * x + y * y + z * z;
        if (length == 0) return a;
        double t = Math.clamp(((p.x() - a.x()) * x + (p.y() - a.y()) * y + (p.z() - a.z()) * z) / length, 0, 1);
        return a.add(x * t, y * t, z * t);
    }

    private static int faint(int argb) { return (argb >>> 24) / 3 << 24 | argb & 0xffffff; }
}
