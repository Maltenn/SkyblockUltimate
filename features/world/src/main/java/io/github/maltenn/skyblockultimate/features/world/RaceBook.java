package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One attempt. An explicit result can bypass the Dungeon Hub position heuristic. */
final class RaceBook {
    record Best(long millis, int version, Map<Integer, Long> splits) {
        static final Best NONE = new Best(0, 0, Map.of());

        Best forRoute(RouteBook.Route route) {
            return route != null && route.hashCode() == version ? this : new Best(millis, 0, Map.of());
        }
    }

    record Result(boolean finished, long millis, boolean best, long delta, boolean learn) {}

    private final Vec3 start;
    private final boolean partial;
    private final Map<Integer, Long> splits = new HashMap<>();
    private Best previous;
    private Long delta;
    private boolean closed;

    private RaceBook(Vec3 start, boolean partial, Best previous) {
        this.start = start;
        this.partial = partial;
        this.previous = previous;
    }

    static RaceBook start(long timer, Vec3 feet, Best best) {
        return new RaceBook(feet, timer > 3000, best);
    }

    boolean partial() { return partial; }
    Long delta() { return delta; }
    Best previous() { return previous; }

    void routeChanged(Best best) {
        previous = best;
        delta = null;
        splits.clear();
    }

    /** After the finish the new best counts, and the difference of this run stays. */
    void saved(Best best) { previous = best; }

    void split(int index, long millis) {
        if (closed || splits.putIfAbsent(index, millis) != null) return;
        Long against = previous.splits().get(index);
        delta = against == null ? null : millis - against;
    }

    boolean finished(long millis, Vec3 lastBar, RouteBook.Route route, boolean walked, long radius) {
        if (route == null)
            return millis >= 10000 && start != null && lastBar != null && start.distanceTo(lastBar) >= 30;
        return walked || nearEnd(lastBar, route, radius);
    }

    private static boolean nearEnd(Vec3 feet, RouteBook.Route route, long radius) {
        return feet != null && RouteWalker.squared(feet, route.stops().getLast().waypoint(), false) <= radius * radius;
    }

    Result finish(long millis, RouteBook.Route route, List<RaceRecorder.Point> points,
                  long radius, boolean learn, boolean force) {
        if (closed || partial) return cancel(millis);
        closed = true;
        delta = previous.millis() == 0 ? null : millis - previous.millis();
        boolean best = previous.millis() == 0 || millis < previous.millis();
        boolean save = points.size() >= 6 && (force || learn && (route == null
                || best && nearEnd(points.getLast().block().center(), route, radius)));
        return new Result(true, millis, best, previous.millis() == 0 ? 0 : millis - previous.millis(), save);
    }

    Result cancel(long millis) {
        closed = true;
        return new Result(false, millis, false, 0, false);
    }

    Best resultBest(Result result, RouteBook.Route route, List<RaceRecorder.Point> points) {
        if (!result.best()) return previous.forRoute(route);
        if (route == null) return new Best(result.millis(), 0, Map.of());
        if (result.learn()) {
            // Only the new recording's timestamps correspond to the newly numbered stops.
            splits.clear();
            for (int i = 0; i < points.size(); i++) splits.put(i, Math.min(result.millis(), points.get(i).millis()));
        }
        return new Best(result.millis(), route.hashCode(), Map.copyOf(splits));
    }
}
