package io.github.maltenn.skyblockultimate.features.world.collect;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;

/**
 * Which place a collector is led to, and the known way there. Without a known way it is the nearest one, as the crow
 * flies. Once a way leads to it the place is held, since a way around a wall first goes away from it and past others.
 * It is given up when it is no longer missing, when the player stood at it and left, or when a known way to another
 * place is less than half as long as what is left of this one. What is left only gets shorter along the way, so the
 * guide cannot go back and forth between two places.
 */
public final class Lead<T> {
    private static final Setting<Boolean> WALKED = Setting.toggle("world.walked_paths.enabled", true);
    /** Standing this close to a place without a find, and leaving it this far behind, says there is nothing to get. */
    private static final double AT = 5, LEFT = 15;
    /** A place this close is at hand, unless a way around a wall is known to be longer than {@link #ROUND}. */
    private static final double HAND = 4, ROUND = 10;
    /** A way to another place has to end this close to it. */
    private static final double ENDS = 6;
    /** A pad is quick, however far it throws. */
    private static final double LEAP = 10;
    /** Asks without a way, about four seconds, until the last known length is worth nothing. A fall is shorter. */
    private static final int LOST = 10;

    private final Settings settings;
    private final Function<T, Vec3> place;
    private final ToDoubleBiFunction<T, Vec3> distance;
    private final boolean skips;
    private final WalkedPaths.Trail trail, beside;
    private final Set<T> passed = new HashSet<>();
    private T target, visited;
    private Vec3 at;
    private boolean held;
    private Route way = Route.NONE;
    private double length, left;
    private int lost;

    /** @param skips whether a place that was visited in vain is left for last even where no way is known */
    public Lead(WalkedPaths paths, Settings settings, Function<T, Vec3> place, ToDoubleBiFunction<T, Vec3> distance,
            boolean skips) {
        this.settings = settings;
        this.place = place;
        this.distance = distance;
        this.skips = skips;
        trail = paths.trail();
        beside = paths.trail();
    }

    /**
     * The place to lead to, or null when none is missing. For every second or so and when the list changes.
     *
     * @param again false keeps the last place although no way is known
     */
    public T choose(Vec3 feet, List<T> missing, boolean again) {
        if (!settings.get(WALKED)) release();
        else if (held) follow(feet, true);
        if (target != null && !missing.contains(target)) aim(null);
        if (target != null && leftBehind(feet)) {
            passed.add(target);
            aim(null);
        }
        if (missing.isEmpty()) return null;
        if (!passed.isEmpty() && passed.containsAll(missing)) passed.clear();
        if (target == null || !held && again) aim(nearest(feet, missing, null));
        else if (held) {
            T other = nearest(feet, missing, target);
            if (other != null && closer(feet, other)) aim(other);
        }
        return target;
    }

    /** The way to the chosen place. At least every 10 ticks, also for a player who stands still: ways load late. */
    public Route follow(Vec3 feet, boolean wanted) {
        if (!wanted || target == null || !settings.get(WALKED)) {
            release();
            return way;
        }
        Route next = trail.to(feet, at);
        if (next != way) {
            way = next;
            length = length(next);
        }
        if (next.isEmpty()) lost++;
        else {
            held = true;
            lost = 0;
            left = next.points().getFirst().distanceTo(feet) + length;
        }
        return next;
    }

    public Route way() { return way; }
    public T target() { return target; }
    /** Whether a known way fixed the place, so that a nearer one does not count. */
    public boolean held() { return held; }

    /** Without the places that were visited in vain. */
    public List<T> ahead(List<T> missing) {
        return passed.isEmpty() ? missing : missing.stream().filter(p -> !passed.contains(p)).toList();
    }

    /** The led place first, then the others in their order. */
    public List<T> marked(List<T> sorted, int limit) {
        if (target == null || sorted.isEmpty() || sorted.getFirst().equals(target))
            return sorted.subList(0, Math.min(limit, sorted.size()));
        List<T> marked = new ArrayList<>(limit);
        marked.add(target);
        for (T other : sorted) {
            if (marked.size() >= limit) break;
            if (!other.equals(target)) marked.add(other);
        }
        return marked;
    }

    /** Leads nowhere until the next choice. */
    public void rest() { aim(null); }

    public void clear() {
        aim(null);
        passed.clear();
    }

    private void release() {
        held = false;
        way = Route.NONE;
        lost = 0;
        if (!skips) passed.clear();
    }

    private void aim(T next) {
        target = next;
        at = next == null ? null : place.apply(next);
        visited = null;
        held = false;
        way = Route.NONE;
        lost = 0;
    }

    private boolean leftBehind(Vec3 feet) {
        double away = distance.applyAsDouble(target, feet);
        // Behind a wall the way there still begins: only its end is a visit.
        if (away <= AT) visited = way.isEmpty() || left <= ROUND ? target : null;
        else return away >= LEFT && target.equals(visited) && (held || skips);
        return false;
    }

    private T nearest(Vec3 feet, List<T> missing, T but) {
        T best = null;
        double least = Double.POSITIVE_INFINITY;
        for (T each : missing) {
            double away = distance.applyAsDouble(each, feet);
            if (away < least && !each.equals(but) && !passed.contains(each)) {
                least = away;
                best = each;
            }
        }
        return best;
    }

    private boolean closer(Vec3 feet, T other) {
        boolean unknown = lost >= LOST;
        double rest = unknown ? distance.applyAsDouble(target, feet) : left;
        double away = distance.applyAsDouble(other, feet);
        // No way is shorter than the straight line, so most of the time there is nothing to search.
        if (away * 2 >= rest) return false;
        if (unknown) return true;
        Vec3 there = place.apply(other);
        Route to = beside.to(feet, there);
        if (to.isEmpty()) return away <= HAND;
        return to.points().getLast().distanceTo(there) <= ENDS
                && (to.points().getFirst().distanceTo(feet) + length(to)) * 2 < rest;
    }

    /** From the first point of a way to its target. */
    private static double length(Route way) {
        if (way.isEmpty()) return 0;
        var points = way.points();
        double sum = points.getLast().distanceTo(way.target());
        for (int i = 1; i < points.size(); i++)
            sum += way.ground().get(i) == Ground.LEAP ? LEAP : points.get(i).distanceTo(points.get(i - 1));
        return sum;
    }
}
