package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;

/**
 * A way to one secret in the world, at foot height.
 *
 * @param points empty when only the direction is known
 * @param kinds how each point is reached: on foot, with a warp or with a pearl
 * @param walked the player went it before; otherwise it was worked out from the blocks
 * @param arrives the secret can be taken from the last point; otherwise nobody knows the rest
 */
record RoomWay(RoomGoal goal, List<Vec3> points, List<String> kinds, boolean walked, boolean arrives) {
    /** Closer than this is on the way. */
    static final double ON = 4;

    static RoomWay straight(RoomGoal goal) { return new RoomWay(goal, List.of(), List.of(), false, false); }

    /** @param index the point of the way that this one lies at or after */
    record Spot(int index, Vec3 point, double off) {}

    boolean onFoot(int index) { return kinds.get(index).equals(RoomRoute.WALK); }

    Spot nearest(Vec3 feet, int from, int to) {
        Spot best = null;
        for (int i = from; i < Math.min(to, points.size()); i++) {
            Vec3 point = i + 1 < points.size() && onFoot(i + 1) ? closest(points.get(i), points.get(i + 1), feet) : points.get(i);
            double off = point.distanceTo(feet);
            if (best == null || off < best.off) best = new Spot(i, point, off);
        }
        return best;
    }

    /** Blocks from a spot to the secret. */
    double left(Spot spot) {
        double left = 0;
        Vec3 at = spot.point;
        for (int i = spot.index + 1; i < points.size(); i++) {
            left += onFoot(i) ? at.distanceTo(points.get(i)) : RoomRoute.THROW;
            at = points.get(i);
        }
        return left;
    }

    /** The point of a straight stretch that is closest to p. */
    static Vec3 closest(Vec3 a, Vec3 b, Vec3 p) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z(), length = x * x + y * y + z * z;
        if (length == 0) return a;
        double t = Math.clamp(((p.x() - a.x()) * x + (p.y() - a.y()) * y + (p.z() - a.z()) * z) / length, 0, 1);
        return a.add(x * t, y * t, z * t);
    }
}
