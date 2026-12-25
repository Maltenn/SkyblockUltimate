package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes down one visit to a room. Detours between two secrets drop out: coming back to a place cuts everything since,
 * so fights and wrong turns leave no trace. World positions, because the room's rotation is often known later.
 */
final class RouteRecorder {
    private static final int LIMIT = 600;
    private static final double BACK = 1.5, JUMP = 6;
    /** A warp answers at once, a pearl flies. */
    static final long WARP_MS = 800, PEARL_MS = 6_000;

    /** @param at the block the feet were in, or the block of a secret */
    private record Point(String kind, Vec3 at, long time) {
        boolean secret() { return !kind.equals(RoomRoute.WALK) && !kind.equals(RoomRoute.WARP) && !kind.equals(RoomRoute.PEARL); }
    }

    private final List<Point> points = new ArrayList<>();
    private int leg;
    private Vec3 last;
    private String thrown = "";
    private long thrownAt;

    void reset() {
        points.clear();
        leg = 0;
        last = null;
        thrown = "";
    }

    void used(String item, long now) {
        String kind = switch (item) {
            case "ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END", "ETHERWARP_CONDUIT",
                    // Wither Impact.
                    "NECRON_BLADE", "HYPERION", "ASTRAEA", "SCYLLA", "VALKYRIE" -> RoomRoute.WARP;
            case "ENDER_PEARL" -> RoomRoute.PEARL;
            default -> "";
        };
        if (kind.isEmpty()) return;
        thrown = kind;
        thrownAt = now;
    }

    /** Every two ticks. */
    void feet(Vec3 feet, long now) {
        if (last != null && last.distanceTo(feet) < 1) return;
        boolean jump = last != null && (Math.hypot(feet.x() - last.x(), feet.z() - last.z()) > JUMP || feet.y() - last.y() > JUMP);
        if (jump) {
            boolean own = !thrown.isEmpty() && now - thrownAt <= (thrown.equals(RoomRoute.WARP) ? WARP_MS : PEARL_MS);
            // A leap to a teammate, a death or a lag jump: nobody could follow that.
            if (!own) reset();
        }
        last = feet;
        for (int i = leg; i < points.size() - 1; i++) {
            if (points.get(i).at.distanceTo(feet) > BACK) continue;
            points.subList(i + 1, points.size()).clear();
            return;
        }
        if (points.size() >= LIMIT) reset();
        points.add(new Point(jump && !points.isEmpty() ? thrown : RoomRoute.WALK, feet, now));
        // A pearl lands once. Of several quick warps the later ones are still on their way when the first lands.
        if (jump && thrown.equals(RoomRoute.PEARL)) thrown = "";
    }

    /**
     * Null while the way to it is unknown or does not fit. The game confirms a chest or a lever a moment after the
     * click, so the secret belongs where the player was then: steps and warps since are the way to the next one.
     */
    RoomRoute secret(String room, RoomFrame frame, String kind, Vec3 block, long now) {
        if (points.isEmpty()) return null;
        int near = points.size() - 1;
        for (int i = near - 1; i >= leg && now - points.get(i + 1).time <= SecretSignals.CONFIRM_MS; i--) {
            if (points.get(i).at.distanceTo(block) < points.get(near).at.distanceTo(block)) near = i;
        }
        leg = Math.max(leg, near + 1) + 1;
        points.add(leg - 1, new Point(kind, block, now));
        for (double slack = .7; slack < 4; slack *= 1.6) {
            var steps = steps(frame, slack);
            if (steps == null) return null;
            if (steps.size() <= RoomRoute.STEPS) return new RoomRoute(room, false, steps);
        }
        return null;
    }

    private List<RoomRoute.Step> steps(RoomFrame frame, double slack) {
        var kept = new ArrayList<Point>();
        int from = 0;
        while (from < leg) {
            if (points.get(from).secret()) {
                kept.add(points.get(from++));
                continue;
            }
            // A stretch of walking begins with its first block or where a warp landed.
            int to = from;
            while (to + 1 < leg && points.get(to + 1).kind.equals(RoomRoute.WALK)) to++;
            kept.add(points.get(from));
            thin(from, to, slack, kept);
            if (to > from) kept.add(points.get(to));
            from = to + 1;
        }
        var steps = new ArrayList<RoomRoute.Step>();
        for (var point : kept) {
            Vec3 p = frame.toRelative(RoomMark.block(point.at));
            if (!RoomMark.inBounds((int) p.x(), (int) p.y(), (int) p.z())) return null;
            steps.add(new RoomRoute.Step(point.kind, (int) p.x(), (int) p.y(), (int) p.z()));
        }
        return steps;
    }

    /** Keeps the points that a straight line would miss by more than the slack. */
    private void thin(int from, int to, double slack, List<Point> kept) {
        int far = -1;
        double most = slack;
        for (int i = from + 1; i < to; i++) {
            double off = points.get(i).at.distanceTo(RouteGuide.closest(points.get(from).at, points.get(to).at, points.get(i).at));
            if (off <= most) continue;
            most = off;
            far = i;
        }
        if (far < 0) return;
        thin(from, far, slack, kept);
        kept.add(points.get(far));
        thin(far, to, slack, kept);
    }
}
