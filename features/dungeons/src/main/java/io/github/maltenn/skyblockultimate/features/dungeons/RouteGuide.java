package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * The rest of a way to a secret. Where the player walked it before it looks different from where it was worked out. Blocks in front
 * hide all of it, a mere direction too: the game does not show where a secret behind a wall is.
 */
final class RouteGuide {
    private static final double LIFT = .6, JOIN = 2.5;
    private static final int AHEAD = 4;
    /** Worked out ground comes in pieces this long, in blocks, and in this many. */
    private static final double PIECE = 2;
    private static final int PIECES = 40;
    static final int BREAK = 0xffffb454, EMPTY = 0xffff5555;
    private RoomWay way;
    private int whole, charges;
    private String number = "";
    private Predicate<Vec3> stands = _ -> true;
    private Vec3 feet;
    private int at;
    private List<Shape> drawn = List.of();
    /** The lines of each stretch of the way, by the point it ends at, once they were needed. */
    private List<List<Shape>> parts = List.of();

    /** @param number which secret of the room this is, like "2/5" */
    List<Shape> draw(RoomWay way, String number, Vec3 feet) { return draw(way, number, feet, _ -> true, -1); }

    /**
     * @param stands whether a block of a wall on the way is still there
     * @param charges what the Dungeonbreaker has left, -1 unknown
     */
    List<Shape> draw(RoomWay way, String number, Vec3 feet, Predicate<Vec3> stands, int charges) {
        this.stands = stands;
        int whole = 0;
        for (int i = 0; i < way.digs().size(); i++) for (int k = 0; k < way.digs().get(i).size(); k++) if (stands.test(way.digs().get(i).get(k))) whole++;
        // The count only matters while there is something to break.
        if (whole == 0) charges = -1;
        if (way == this.way && number.equals(this.number) && feet.distanceTo(this.feet) < .05 && whole == this.whole && charges == this.charges) return drawn;
        this.whole = whole;
        this.charges = charges;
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
        // A door has the mark of the step that leads to it.
        if (!goal.door()) out.add(new Shape.Outline(new Box(goal.block(), goal.block().add(1, 1, 1)), color, false, false));
        if (!goal.door()) out.add(new Shape.Label(goal.centre().add(0, 1.1, 0), (points.isEmpty() ? "" : number + " ") + RoomMark.kindName(goal.kind()),
                color, false, true));
        if (points.isEmpty()) {
            // Only the direction, as far as it can be seen.
            out.add(new Shape.Line(feet.add(0, 1, 0), goal.centre(), faint(color), false));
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
        if (spot.off() > JOIN) out.add(new Shape.Line(feet.add(0, LIFT, 0), from, faint(color), false, Ground.LEAP));
        boolean named = false, broken = false;
        for (int i = at + 1; i < points.size(); i++) {
            Vec3 to = points.get(i).add(0, LIFT, 0);
            if (way.onFoot(i)) {
                // The pieces stay where they are in the world: the stretch the player is on only loses what lies behind.
                List<Shape> part = parts.get(i);
                if (part == null) {
                    ground(points.get(i - 1).add(0, LIFT, 0), to, color, part = new ArrayList<>());
                    parts.set(i, part);
                }
                if (i == at + 1) part = ahead(part, from, to, color);
                for (int k = 0; k < part.size() && (way.walked() || out.size() < PIECES); k++) out.add(part.get(k));
            } else if (way.dig(i)) {
                broken |= wall(i, points.get(i - 1), broken, out);
                out.add(new Shape.Line(from, to, color, false, Ground.LEAP));
            } else {
                out.add(new Shape.Line(from, to, faint(color), false, Ground.LEAP));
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
        out.add(new Shape.Line(from, goal.centre(), way.arrives() ? color : faint(color), false));
        return out;
    }

    /**
     * What to break here, as one frame around it. Its front is on the wall the player looks at, and blocks hide the rest. Only
     * the first one says how many there are.
     */
    private boolean wall(int index, Vec3 before, boolean named, List<Shape> out) {
        Vec3 low = null, high = null;
        int count = 0;
        for (var block : way.blocks(index)) {
            if (!stands.test(block)) continue;
            count++;
            low = low == null ? block : new Vec3(Math.min(low.x(), block.x()), Math.min(low.y(), block.y()), Math.min(low.z(), block.z()));
            high = high == null ? block : new Vec3(Math.max(high.x(), block.x()), Math.max(high.y(), block.y()), Math.max(high.z(), block.z()));
        }
        if (count == 0) return false;
        boolean enough = charges < 0 || charges >= count;
        int color = enough ? BREAK : EMPTY;
        var box = new Box(low, high.add(1, 1, 1)).grow(.01);
        out.add(new Shape.Outline(box, color & 0xffffff | 0x38000000, true, false));
        out.add(new Shape.Outline(box, color, false, false));
        if (!named) out.add(new Shape.Label(before.add(0, 2.1, 0), "Break " + count + (enough ? "" : " · " + charges + " left"), color, false, false));
        return true;
    }

    private void ground(Vec3 from, Vec3 to, int color, List<Shape> out) {
        if (way.walked()) {
            out.add(new Shape.Line(from, to, color, false, Ground.WALKED));
            return;
        }
        int parts = Math.max(1, (int) Math.round(from.distanceTo(to) / PIECE));
        for (int i = 0; i < parts; i++) {
            out.add(new Shape.Line(between(from, to, i / (double) parts), between(from, to, (i + 1) / (double) parts), color, false, Ground.MAPPED));
        }
    }

    private static List<Shape> ahead(List<Shape> part, Vec3 from, Vec3 to, int color) {
        double left = from.distanceTo(to);
        var rest = new ArrayList<Shape>();
        for (var shape : part) {
            var line = (Shape.Line) shape;
            if (line.to().distanceTo(to) >= left) continue;
            rest.add(line.from().distanceTo(to) > left ? new Shape.Line(from, line.to(), color, false, line.ground()) : line);
        }
        return rest;
    }

    private static Vec3 between(Vec3 a, Vec3 b, double t) {
        return a.add((b.x() - a.x()) * t, (b.y() - a.y()) * t, (b.z() - a.z()) * t);
    }

    private static int faint(int argb) { return (argb >>> 24) / 3 << 24 | argb & 0xffffff; }
}
