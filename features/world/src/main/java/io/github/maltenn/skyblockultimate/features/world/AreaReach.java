package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** How far places are on foot, where a way is known. A question can search the map: for typed commands and one destination. */
final class AreaReach {
    /** A way has to end this close to the place, else its length says little. */
    private static final double ENDS = 6;
    /** A pad is quick, however far it throws. */
    private static final double LEAP = 10;
    /** Where nobody knows the way it is probably longer than the straight line. */
    private static final double UNKNOWN = 1.5;

    /**
     * @param length the way on foot when {@code walked}, else the straight line
     * @param cost what to compare by
     */
    record Reach(Point point, double length, boolean walked, double cost) {
        /** Whether it is nearer by enough to change to it. */
        boolean beats(Reach now) {
            return walked || now.walked ? cost + 15 <= now.cost : length + 15 <= now.length;
        }
    }

    private final WalkedPaths paths;
    private final Map<Point, WalkedPaths.Trail> trails = new HashMap<>();

    AreaReach(WalkedPaths paths) {
        this.paths = paths;
    }

    Reach to(Vec3 feet, Point point) {
        Vec3 target = new Vec3(point.x() + .5, point.y() + .5, point.z() + .5);
        Route way = trails.computeIfAbsent(point, ignored -> paths.trail()).to(feet, target);
        double straight = point.distance(feet);
        if (way.isEmpty()) return new Reach(point, straight, false, straight * UNKNOWN);
        var points = way.points();
        double length = points.getFirst().distanceTo(feet), rest = points.getLast().distanceTo(target);
        for (int i = 1; i < points.size(); i++)
            length += way.ground().get(i) == Ground.LEAP ? LEAP : points.get(i).distanceTo(points.get(i - 1));
        return rest <= ENDS ? new Reach(point, length + rest, true, length + rest)
                : new Reach(point, straight, false, length + rest * UNKNOWN);
    }

    /** With a ~ where no way is known: the straight line, so the walk is probably longer. */
    static String metres(Reach to) { return (to.walked() ? "" : "~") + Math.round(to.length()) + " m"; }

    /** The best of the few nearest points, or null without any. */
    Reach best(Vec3 feet, List<Point> points, int tried) {
        return near(feet, points).stream().limit(tried).map(p -> to(feet, p))
                .min(Comparator.comparingDouble(Reach::cost)).orElse(null);
    }

    /** Nearest first in a straight line. */
    static List<Point> near(Vec3 feet, List<Point> points) {
        var sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparingDouble(p -> p.distance(feet)));
        return sorted;
    }
}
