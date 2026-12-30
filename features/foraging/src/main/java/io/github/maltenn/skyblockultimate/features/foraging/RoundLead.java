package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.*;
import java.util.function.Function;

/**
 * The place to go to next, and the known way there. The places are visited in a round by walking distance. It is
 * followed as it is, and worked out again only when a place comes or goes out of turn, was visited in vain, or when
 * the player goes somewhere else. So two places about as far away never take turns.
 */
final class RoundLead<T> {
    /** Leaving a place this far behind after a visit says there is nothing to get. */
    private static final double LEFT = 15;
    /** Behind a wall the way there is longer than this: only its end is a visit. */
    private static final double AROUND = 10;
    private static final double THERE = 6;
    /** What is left of the way grew by this much: the player goes somewhere else. */
    private static final double STRAYED = 15;
    /** In the air, or while a new way is worked out, none is known for a moment: the last one stays for this many questions, about two seconds. */
    private static final int KEPT = 5;

    private final Function<T, Vec3> at, stand;
    private final double reach;
    private final WalkedPaths.Trail trail;
    private final WalkedPaths.Round planner;
    /** The places of the round, on a known way or not, and those visited in vain. */
    private Set<T> open = Set.of();
    private final Set<T> passed = new HashSet<>();
    /** What the last round was asked for, by its numbers. */
    private List<T> asked = List.of();
    private List<T> round = List.of();
    private List<Integer> answer;
    private T target;
    private Vec3 end;
    /** What the player skipped since the last question. */
    private T skipped;
    private boolean visited, strayed;
    /** Where the player was when another guide took over, or null while this one leads. */
    private Vec3 paused;
    private Route way = Route.NONE;
    private double length, left, least;
    /** Questions in a row without a way. */
    private int gaps;

    /**
     * @param stand where a way to a place should end
     * @param reach being this close to a place is a visit, and leaving it open then a visit in vain. 0 where the
     *     caller closes visited places itself
     */
    RoundLead(WalkedPaths paths, Function<T, Vec3> at, Function<T, Vec3> stand, double reach) {
        this.at = at;
        this.stand = stand;
        this.reach = reach;
        trail = paths.trail();
        planner = paths.round();
    }

    /** The next one of these, or null while no known way leads to any. */
    T next(Vec3 feet, List<T> places) {
        if (paused != null) {
            strayed |= paused.distanceTo(feet) > STRAYED;
            paused = null;
        }
        T vain = skipped;
        skipped = null;
        if (target != null && reach > 0) {
            double away = at.apply(target).distanceTo(feet);
            if (away <= reach) visited |= way.isEmpty() || left <= AROUND;
            else if (visited && away >= LEFT && places.contains(target)) {
                passed.add(target);
                // Said once: the next visit counts anew.
                visited = false;
                vain = target;
                strayed = true;
            }
        }
        passed.retainAll(places);
        if (passed.size() == places.size()) {
            passed.clear();
            // The next round does not begin with the one just left.
            if (vain != null && places.size() > 1) passed.add(vain);
        }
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

    /** The player does not want to go there: it counts as visited in vain, and the next question leads on. */
    void skip() {
        if (target == null) return;
        skipped = target;
        passed.add(target);
        visited = false;
        strayed = true;
    }

    /**
     * Instead of {@link #next} while another guide leads: the nearest one, for the marks, or null without a
     * round. Asks for nothing, and being at one meanwhile is no visit. The next question goes on with the round, worked
     * out again when the player is somewhere else by then.
     */
    T pause(Vec3 feet, List<T> places) {
        if (paused == null) paused = feet;
        T nearest = null;
        double least = Double.POSITIVE_INFINITY;
        if (!round.isEmpty()) for (T place : places) {
            double away = at.apply(place).distanceTo(feet);
            if (away >= least || passed.contains(place)) continue;
            least = away;
            nearest = place;
        }
        aim(null);
        aim(nearest);
        return target;
    }

    boolean paused() { return paused != null; }

    /** Standing at the place: there is no way left, but the guide goes on from here. */
    boolean there(Vec3 feet) { return target != null && at.apply(target).distanceTo(feet) <= THERE; }

    private void plan(Vec3 feet, Set<T> ahead) {
        // Only the next one was closed: the rest of the round begins right there.
        boolean turn = !strayed && round.size() > 1 && !ahead.contains(round.getFirst())
                && ahead.size() == open.size() - 1 && open.containsAll(ahead);
        var order = new ArrayList<T>();
        // One that opens again at hand comes first.
        if (reach > 0) for (var place : ahead) if (!open.contains(place) && at.apply(place).distanceTo(feet) <= reach) order.add(place);
        for (var place : round) if (ahead.contains(place)) order.add(place);
        open = ahead;
        round = order;
        strayed = false;
        if (turn) return;
        asked = List.copyOf(ahead);
        answer = null;
        planner.over(asked.stream().map(stand).toList(), order.stream().map(asked::indexOf).toList());
    }

    /** None while paused. At least every 10 ticks, also for a player who stands still: ways load in the background. */
    Route follow(Vec3 feet) {
        if (target == null || paused != null) return Route.NONE;
        var next = trail.to(feet, end);
        if (next.isEmpty() && !way.isEmpty() && gaps < KEPT && end.distanceTo(feet) > THERE && !there(feet)) {
            gaps++;
            return way;
        }
        gaps = 0;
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

    T target() { return target; }

    /** What is left of the round, the next place first. Without the places no known way leads to. */
    List<T> round() { return round; }

    /** Leads nowhere until the next question. */
    void rest() {
        aim(null);
        paused = null;
        open = Set.of();
        passed.clear();
        asked = round = List.of();
        answer = null;
        strayed = false;
    }

    private void aim(T next) {
        if (Objects.equals(next, target)) return;
        target = next;
        end = next == null ? null : stand.apply(next);
        visited = false;
        way = Route.NONE;
        least = Double.POSITIVE_INFINITY;
    }
}
