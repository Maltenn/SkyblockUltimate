package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.*;

/**
 * The hive to go to next while the player collects, and the known way there. The hives are visited in a round by
 * walking distance. It is followed as it is, and worked out again only when a hive comes or goes out of turn, was
 * visited in vain, or when the player goes somewhere else. So two hives about as far away never take turns.
 */
final class HiveLead {
    /** A hand reaches this far from the feet. */
    private static final double HAND = 6;
    /** Leaving a hive this far behind after a visit says there is nothing to get. */
    private static final double LEFT = 15;
    /** Behind a wall the way there is longer than this: only its end is a visit. */
    private static final double AROUND = 10;
    /** What is left of the way grew by this much: the player goes somewhere else. */
    private static final double STRAYED = 15;

    private final WalkedPaths.Trail trail;
    private final WalkedPaths.Round planner;
    /** The hives of the round, on a known way or not, and those visited in vain. */
    private Set<Vec3> open = Set.of();
    private final Set<Vec3> passed = new HashSet<>();
    /** What the last round was asked for, by its numbers. */
    private List<Vec3> asked = List.of();
    private List<Vec3> round = List.of();
    private List<Integer> answer;
    private Vec3 target, stand;
    private boolean visited, strayed;
    private Route way = Route.NONE;
    private double length, left, least;

    HiveLead(WalkedPaths paths) {
        trail = paths.trail();
        planner = paths.round();
    }

    /** The next one of these, or null while no known way leads to any. */
    Vec3 next(Vec3 feet, List<Vec3> places) {
        if (target != null) {
            double away = target.distanceTo(feet);
            if (away <= HAND) visited |= way.isEmpty() || left <= AROUND;
            else if (visited && away >= LEFT && places.contains(target)) {
                passed.add(target);
                strayed = true;
            }
        }
        passed.retainAll(places);
        if (passed.size() == places.size()) passed.clear();
        var ahead = new LinkedHashSet<>(places);
        ahead.removeAll(passed);
        if (ahead.isEmpty()) {
            rest();
            return null;
        }
        if (strayed || !ahead.equals(open)) plan(feet, ahead);
        var found = planner.from(feet);
        if (found != null && found != answer) {
            answer = found;
            round = found.stream().map(asked::get).filter(open::contains).toList();
        }
        aim(round.isEmpty() ? null : round.getFirst());
        return target;
    }

    private void plan(Vec3 feet, Set<Vec3> ahead) {
        // Only the next one was emptied: the rest of the round begins right there.
        boolean turn = !strayed && round.size() > 1 && !ahead.contains(round.getFirst())
                && ahead.size() == open.size() - 1 && open.containsAll(ahead);
        var order = new ArrayList<Vec3>();
        // One that fills up again at hand comes first.
        for (var place : ahead) if (!open.contains(place) && place.distanceTo(feet) <= HAND) order.add(place);
        for (var place : round) if (ahead.contains(place)) order.add(place);
        open = ahead;
        round = order;
        strayed = false;
        if (turn) return;
        asked = List.copyOf(ahead);
        answer = null;
        planner.over(asked.stream().map(HiveLead::stand).toList(), order.stream().map(asked::indexOf).toList());
    }

    /** At least every 10 ticks, also for a player who stands still: ways load in the background. */
    Route follow(Vec3 feet) {
        if (target == null) return Route.NONE;
        var next = trail.to(feet, stand);
        if (next != way) {
            way = next;
            length = 0;
            var points = next.points();
            for (int i = 1; i < points.size(); i++) length += points.get(i).distanceTo(points.get(i - 1));
        }
        if (!next.isEmpty()) {
            left = next.points().getFirst().distanceTo(feet) + length;
            if (left > least + STRAYED) {
                strayed = true;
                least = left;
            }
            least = Math.min(least, left);
        }
        return next;
    }

    Vec3 target() { return target; }

    /** Leads nowhere until the next question. */
    void rest() {
        aim(null);
        open = Set.of();
        passed.clear();
        asked = round = List.of();
        answer = null;
        strayed = false;
    }

    private void aim(Vec3 next) {
        if (Objects.equals(next, target)) return;
        target = next;
        stand = next == null ? null : stand(next);
        visited = false;
        way = Route.NONE;
        least = Double.POSITIVE_INFINITY;
    }

    /** Where to stand: the listed place within reach of the hive, else a little below it, since a hive hangs on a tree. */
    private static Vec3 stand(Vec3 hive) {
        Vec3 best = null;
        for (var place : HuntPlaces.of("honeyhive")) {
            double away = place.distanceTo(hive);
            if (away <= HAND && (best == null || away < best.distanceTo(hive))) best = place;
        }
        return best == null ? hive.add(.5, -2, .5) : best.add(.5, 0, .5);
    }
}
