package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes down one visit to a room. Detours on the way to a secret drop out: coming back to a place cuts everything since,
 * so fights and wrong turns leave no trace. World positions, because the room's rotation is often known later.
 */
final class RouteRecorder {
    private static final int LIMIT = 600;
    private static final double BACK = 1.5, JUMP = 6, HOP = 4.2;
    /** Faster than any fall in two ticks. */
    private static final double DROP = 9;
    /** The furthest an Aspect goes without Etherwarp. */
    static final double REACH = 12.9;
    /** A warp answers after the ping, a pearl flies. */
    static final long WARP_MS = 1_000, PEARL_MS = 6_000;

    /** @param at the block the feet were in, or the block of a secret */
    private record Point(String kind, Vec3 at, long time) {
        boolean secret() { return !walk() && !kind.equals(RoomRoute.WARP) && !kind.equals(RoomRoute.PEARL); }
        boolean walk() { return kind.equals(RoomRoute.WALK); }
        /** On a block, slab or carpet, not in the middle of a jump. */
        boolean stands() { return Math.abs(at.y() * 16 - Math.rint(at.y() * 16)) < .01; }
    }

    /** @param point where the player was, as a number of the points */
    private record Throw(String kind, boolean far, long at, int point) {
        boolean spent(long now) { return now - at > (kind.equals(RoomRoute.PEARL) ? PEARL_MS : WARP_MS); }
    }

    /** @param whole it begins at a door or at a secret, not in the middle of the room */
    record Leg(RoomRoute route, boolean whole) {}

    private final List<Point> points = new ArrayList<>();
    private final List<Throw> thrown = new ArrayList<>();
    /** The first point after the last secret. */
    private int leg;
    private Vec3 last;
    private boolean entered = true, dead;

    /** A new room. */
    void reset() {
        lost();
        entered = true;
        dead = false;
    }

    private void lost() {
        points.clear();
        thrown.clear();
        leg = 0;
        last = null;
        entered = false;
    }

    /** A ghost flies through the room and takes nothing: the next secret begins anew. */
    void died() {
        lost();
        dead = true;
    }

    /** Whoever comes later finds a wall there. The way is worked out anew each time, so this one is not kept. */
    void dug() {
        boolean dead = this.dead;
        lost();
        this.dead = dead;
    }

    void used(String item, boolean sneaking, long now) {
        String kind = switch (item) {
            case "ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END", "ETHERWARP_CONDUIT", "NECRON_BLADE", "HYPERION", "ASTRAEA", "SCYLLA", "VALKYRIE" -> RoomRoute.WARP;
            case "ENDER_PEARL" -> RoomRoute.PEARL;
            default -> "";
        };
        if (kind.isEmpty() || points.isEmpty()) return;
        thrown.removeIf(t -> t.spent(now));
        thrown.add(new Throw(kind, sneaking || item.equals("ETHERWARP_CONDUIT"), now, points.size() - 1));
    }

    /** Every two ticks. */
    void feet(Vec3 feet, long now) {
        if (dead || last != null && last.distanceTo(feet) < 1) return;
        Throw own = null;
        if (last != null) {
            double up = feet.y() - last.y(), far = last.distanceTo(feet);
            boolean jump = Math.hypot(feet.x() - last.x(), feet.z() - last.z()) > JUMP || up > JUMP || up < -DROP;
            if (!thrown.isEmpty() && far > HOP) own = landed(jump || up > HOP / 2, now);
            // A leap to a teammate or a lag jump: nobody could follow that.
            if (jump && own == null) lost();
        }
        last = feet;
        if (own != null) {
            // The way ends where it was thrown, not where the player walked to meanwhile.
            if (own.point >= leg && own.point < points.size() - 1) points.subList(own.point + 1, points.size()).clear();
            Vec3 start = points.getLast().at;
            int hops = own.kind.equals(RoomRoute.WARP) && !own.far ? (int) Math.ceil(start.distanceTo(feet) / REACH) : 1;
            for (int i = 1; i <= hops; i++) {
                double t = i / (double) hops;
                points.add(new Point(own.kind, start.add((feet.x() - start.x()) * t, (feet.y() - start.y()) * t, (feet.z() - start.z()) * t), now));
            }
            thrown.replaceAll(t -> t.kind.equals(RoomRoute.WARP) ? new Throw(t.kind, t.far, t.at, points.size() - 1) : t);
        }
        boolean back = back(feet);
        if (own != null || back && !points.isEmpty() && points.getLast().at.distanceTo(feet) < 1) return;
        if (points.size() >= LIMIT) lost();
        last = feet;
        points.add(new Point(RoomRoute.WALK, feet, now));
    }

    /** The throw that brought the player here. A pearl is only believed over a distance that nobody runs. */
    private Throw landed(boolean jump, long now) {
        thrown.removeIf(t -> t.spent(now));
        Throw best = null;
        for (var t : thrown) if ((jump || t.kind.equals(RoomRoute.WARP)) && (best == null || !best.kind.equals(RoomRoute.WARP) && t.kind.equals(RoomRoute.WARP))) best = t;
        thrown.remove(best);
        return best;
    }

    /** Cuts everything since the first time the player was here. */
    private boolean back(Vec3 feet) {
        double since = points.isEmpty() ? 0 : points.getLast().at.distanceTo(feet);
        int cut = -1;
        for (int i = points.size() - 2; i >= leg; i--) {
            Point a = points.get(i), b = points.get(i + 1);
            double t = b.walk() ? along(a.at, b.at, feet) : 0, length = a.at.distanceTo(b.at);
            // The step just taken is always near.
            if (since + length * (1 - t) > 2 * BACK && off(a.at, b.at, t, feet) <= BACK) cut = i;
            since += length;
        }
        if (cut < 0) return false;
        points.subList(cut + 1, points.size()).clear();
        return true;
    }

    /** Which part of a straight stretch is closest to p, 0 to 1. */
    private static double along(Vec3 a, Vec3 b, Vec3 p) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z(), length = x * x + y * y + z * z;
        return length == 0 ? 0 : Math.clamp(((p.x() - a.x()) * x + (p.y() - a.y()) * y + (p.z() - a.z()) * z) / length, 0, 1);
    }

    private static double off(Vec3 a, Vec3 b, double t, Vec3 p) {
        double x = a.x() + (b.x() - a.x()) * t - p.x(), y = a.y() + (b.y() - a.y()) * t - p.y(), z = a.z() + (b.z() - a.z()) * t - p.z();
        return Math.sqrt(x * x + y * y + z * z);
    }

    /**
     * A find, before it is clear whether it is a secret or loot. The game confirms a chest or a lever a moment after the
     * click, so the find belongs where the player was then: steps and warps since are the way to the next one.
     */
    void reach(String kind, Vec3 block, long now) {
        if (find(kind, block) >= 0) return;
        dead = false;
        int near = points.size() - 1;
        for (int i = near - 1; i >= leg && now - points.get(i + 1).time <= SecretSignals.CONFIRM_MS; i--) {
            if (points.get(i).at.distanceTo(block) < points.get(near).at.distanceTo(block)) near = i;
        }
        int at = Math.max(leg, near + 1);
        points.add(at, new Point(kind, block, now));
        leg = at + 1;
        thrown.replaceAll(t -> t.point < at ? t : new Throw(t.kind, t.far, t.at, t.point + 1));
    }

    private int find(String kind, Vec3 block) {
        for (int i = points.size() - 1; i >= 0; i--)
            if (points.get(i).kind.equals(kind) && points.get(i).at.equals(block)) return i;
        return -1;
    }

    /** It was loot, or a secret nobody should be led to. */
    void drop(String kind, Vec3 block) {
        int at = find(kind, block);
        if (at < 0) return;
        points.remove(at);
        leg = 0;
        for (int i = 0; i < points.size(); i++) if (points.get(i).secret()) leg = i + 1;
        thrown.replaceAll(t -> t.point < at ? t : new Throw(t.kind, t.far, t.at, t.point - 1));
        // Nothing is left that a throw could begin at.
        if (points.isEmpty()) thrown.clear();
    }

    /** The way to a find. Null while it is unknown or does not fit. */
    Leg take(String room, RoomFrame frame, String kind, Vec3 block) {
        int at = find(kind, block), begin = Math.max(0, at);
        if (at < 0) return null;
        while (begin > 0 && !points.get(begin - 1).secret()) begin--;
        if (begin > 0) begin--;
        var way = List.copyOf(points.subList(begin, at + 1));
        boolean whole = entered || way.getFirst().secret();
        points.subList(0, at).clear();
        leg -= at;
        thrown.replaceAll(t -> new Throw(t.kind, t.far, t.at, t.point - at));
        if (way.size() < 2) return null;
        for (double slack = .7; slack < 4; slack *= 1.6) {
            var steps = steps(way, frame, slack);
            if (steps == null) return null;
            if (steps.size() <= RoomRoute.STEPS) return new Leg(new RoomRoute(room, false, steps), whole);
        }
        return null;
    }

    private static List<RoomRoute.Step> steps(List<Point> way, RoomFrame frame, double slack) {
        var kept = new ArrayList<Point>();
        for (int from = 0; from < way.size();) {
            if (way.get(from).secret()) {
                kept.add(way.get(from++));
                continue;
            }
            // A stretch of walking begins with its first block or where a warp landed.
            int to = from;
            while (to + 1 < way.size() && way.get(to + 1).walk()) to++;
            var stretch = grounded(way.subList(from, to + 1));
            kept.add(stretch.getFirst());
            thin(stretch, 0, stretch.size() - 1, slack, kept);
            if (stretch.size() > 1) kept.add(stretch.getLast());
            from = to + 1;
        }
        var steps = new ArrayList<RoomRoute.Step>();
        for (var point : kept) {
            Vec3 p = frame.toRelative(RoomMark.block(point.at));
            if (!RoomMark.inBounds((int) p.x(), (int) p.y(), (int) p.z())) return null;
            var step = new RoomRoute.Step(point.kind, (int) p.x(), (int) p.y(), (int) p.z());
            if (steps.isEmpty() || !steps.getLast().equals(step)) steps.add(step);
        }
        return steps;
    }

    /** Without the middle of jumps: the line goes from take-off to landing. A long fall keeps its shape. */
    private static List<Point> grounded(List<Point> stretch) {
        var out = new ArrayList<Point>();
        for (int i = 0; i < stretch.size(); i++) {
            var point = stretch.get(i);
            if (i > 0 && !point.stands()) {
                int next = i;
                while (next < stretch.size() && !stretch.get(next).stands()) next++;
                if (next < stretch.size() && out.getLast().stands() && out.getLast().at.distanceTo(stretch.get(next).at) <= 8) {
                    i = next - 1;
                    continue;
                }
            }
            out.add(point);
        }
        return out;
    }

    /** Keeps the points that a straight line would miss by more than the slack. */
    private static void thin(List<Point> way, int from, int to, double slack, List<Point> kept) {
        int far = -1;
        double most = slack;
        for (int i = from + 1; i < to; i++) {
            Vec3 a = way.get(from).at, b = way.get(to).at, p = way.get(i).at;
            double off = off(a, b, along(a, b, p), p);
            if (off <= most) continue;
            most = off;
            far = i;
        }
        if (far < 0) return;
        thin(way, from, far, slack, kept);
        kept.add(way.get(far));
        thin(way, far, to, slack, kept);
    }
}
