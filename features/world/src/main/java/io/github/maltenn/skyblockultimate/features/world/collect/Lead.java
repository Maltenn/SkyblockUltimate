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
 * Which place a collector is led to, and the known way there. The places that known ways lead to are visited in a
 * round, ordered by walking distance ({@link WalkedPaths.Round}). It is followed as it is, and worked out again only
 * when a place is found out of turn, comes new or was visited in vain, or when the player left the way or lost it.
 * Places without a way come after the round, except one at hand.
 *
 * <p>While another guide leads, the lead is {@linkplain #pause paused}: it keeps its round and asks for
 * no way.
 *
 * <p>Without a round the next place is the nearest one, as the crow flies. Once a way leads to it the place is held,
 * since a way around a wall first goes away from it and past others. It is given up when it is no longer missing, when
 * the player stood at it and left, or when a known way to another place is less than half as long as what is left of
 * this one. What is left only gets shorter along the way, so the guide cannot go back and forth between two places.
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
    /** What is left of the way grew by this much: the player goes somewhere else. */
    private static final double STRAYED = 15;

    private final Settings settings;
    private final Function<T, Vec3> place;
    private final ToDoubleBiFunction<T, Vec3> distance;
    private final boolean skips;
    private final WalkedPaths.Trail trail, beside;
    private final WalkedPaths.Round planner;
    private final Set<T> passed = new HashSet<>();
    /** The places the last round was asked for, by its numbers. */
    private List<T> asked = List.of();
    /** Those of them that are still open, on the round or not. */
    private final Set<T> covered = new HashSet<>();
    private List<T> round = List.of();
    private List<Integer> answer;
    private boolean wanted, news, strayed;
    /** Whether the loss of the way was answered with a new round already. */
    private boolean gaveUp;
    /** The last is a place at hand that the round leaves out. */
    private T target, visited, detour;
    private Vec3 at;
    /** Where the player was when another guide took over, or null while this one leads. */
    private Vec3 paused;
    private boolean held;
    private Route way = Route.NONE;
    private double length, left, least;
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
        planner = paths.round();
    }

    /**
     * The place to lead to, or null when none is missing. For every second or so and when the list changes.
     *
     * @param again false keeps the last place although no way is known
     */
    public T choose(Vec3 feet, List<T> missing, boolean again) {
        if (!settings.get(WALKED)) release();
        else if (held) follow(feet, true);
        boolean moved = paused != null && paused.distanceTo(feet) > STRAYED;
        paused = null;
        if (target != null && !missing.contains(target)) aim(null);
        boolean vain = target != null && leftBehind(feet);
        if (vain) {
            passed.add(target);
            aim(null);
        }
        if (missing.isEmpty()) {
            forget();
            return null;
        }
        if (!passed.isEmpty() && passed.containsAll(missing)) passed.clear();
        if (wanted) {
            // The old round leads until there is one from here.
            if (moved) ask(missing);
            plan(feet, missing, vain);
        }
        if (!round.isEmpty()) {
            if (target == null || !target.equals(detour)) {
                T hand = atHand(feet, missing), next = hand == null ? round.getFirst() : hand;
                if (!next.equals(target)) aim(next);
                detour = hand;
            }
        } else if (target == null || !held && again) aim(nearest(feet, missing, null));
        else if (held) {
            T other = nearest(feet, missing, target);
            if (other != null && closer(feet, other)) aim(other);
        }
        return target;
    }

    /**
     * Instead of {@link #choose} while another guide leads: the nearest place, for the marks. Being at one meanwhile is no
     * visit. The next choice goes on with the round, worked out again when the player is somewhere else by then.
     */
    public T pause(Vec3 feet, List<T> missing) {
        if (paused == null) paused = feet;
        if (!missing.isEmpty() && passed.containsAll(missing)) passed.clear();
        aim(nearest(feet, missing, null));
        return target;
    }

    /** The way to the chosen place, none while paused. At least every 10 ticks, also for a player who stands still: ways load late. */
    public Route follow(Vec3 feet, boolean wanted) {
        if (!wanted || !settings.get(WALKED)) {
            release();
            return way;
        }
        this.wanted = true;
        if (target == null || paused != null) return way;
        listen(feet);
        Route next = trail.to(feet, at);
        if (next != way) {
            way = next;
            length = length(next);
        }
        if (next.isEmpty()) {
            // At the place itself there is no way left, and that is no loss.
            if (++lost >= LOST && !gaveUp && distance.applyAsDouble(target, feet) > AT) strayed = gaveUp = true;
        } else {
            left = next.points().getFirst().distanceTo(feet) + length;
            if (!held) least = left;
            else if (left > least + STRAYED) {
                strayed = true;
                least = left;
            }
            least = Math.min(least, left);
            held = true;
            gaveUp = false;
            lost = 0;
        }
        return next;
    }

    public Route way() { return way; }

    /** Standing at the place: there is no way left, but the guide goes on from here. */
    public boolean there(Vec3 feet) { return target != null && distance.applyAsDouble(target, feet) <= AT; }

    public T target() { return target; }
    /** Whether a known way fixed the place, so that a nearer one does not count. */
    public boolean held() { return held; }

    /** Whether there is more to choose by than at the last choice: worth a new one also for a player who stands still. */
    public boolean news() { return wanted && paused == null && target != null && (news || strayed || asked.isEmpty()); }
    /** What is left of the round, the next place first. Empty without one. The same list until it changes. */
    public List<T> round() { return round; }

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
        paused = null;
        passed.clear();
        forget();
    }

    private void forget() {
        asked = round = List.of();
        covered.clear();
        answer = null;
        news = strayed = false;
    }

    /** Keeps the round in step with what is open, and asks for a new one where it no longer fits. */
    private void plan(Vec3 feet, List<T> missing, boolean vain) {
        boolean same = same(missing);
        if (!same && !vain && inTurn(missing)) strayed = false;
        else if (strayed || !same) ask(missing);
        listen(feet);
        if (news && covered.size() < asked.size()) {
            // Found since it was asked for: this order still goes there, and what follows is only good from there.
            ask(missing);
            listen(feet);
        }
        if (news) take();
    }

    private void ask(List<T> missing) {
        strayed = news = false;
        asked = List.copyOf(ahead(missing));
        covered.clear();
        covered.addAll(asked);
        round = round.stream().filter(covered::contains).toList();
        answer = null;
        planner.over(asked.stream().map(place).toList(), round.stream().map(asked::indexOf).toList());
    }

    /** Whether only the next place was found: the rest of the round begins right there. */
    private boolean inTurn(List<T> missing) {
        if (round.size() < 2 || missing.contains(round.getFirst())) return false;
        covered.remove(round.getFirst());
        round = round.subList(1, round.size());
        return same(missing);
    }

    private void take() {
        news = false;
        round = answer.stream().map(asked::get).filter(covered::contains).toList();
    }

    /** Whether the same places are open as last time. */
    private boolean same(List<T> missing) {
        int open = 0;
        for (T each : missing) {
            if (passed.contains(each)) continue;
            if (!covered.contains(each)) return false;
            open++;
        }
        return open == covered.size();
    }

    private void listen(Vec3 feet) {
        if (asked.isEmpty()) return;
        var next = planner.from(feet);
        if (next == null || next == answer) return;
        answer = next;
        news = true;
    }

    /** A place right here that the round leaves out. */
    private T atHand(Vec3 feet, List<T> missing) {
        for (T each : missing) {
            if (distance.applyAsDouble(each, feet) <= HAND && !passed.contains(each) && !round.contains(each)) return each;
        }
        return null;
    }

    private void release() {
        wanted = false;
        forget();
        held = false;
        way = Route.NONE;
        lost = 0;
        if (!skips) passed.clear();
    }

    private void aim(T next) {
        target = next;
        at = next == null ? null : place.apply(next);
        visited = detour = null;
        held = gaveUp = false;
        way = Route.NONE;
        lost = 0;
    }

    private boolean leftBehind(Vec3 feet) {
        double away = distance.applyAsDouble(target, feet);
        // Behind a wall the way there still begins: only its end is a visit.
        if (away <= AT) visited = way.isEmpty() || left <= ROUND ? target : null;
        else return away >= LEFT && (target.equals(detour) || target.equals(visited) && (held || skips || !round.isEmpty()));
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
