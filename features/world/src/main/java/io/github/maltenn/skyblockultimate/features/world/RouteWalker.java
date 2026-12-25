package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.OptionalDouble;

/** Indices follow storage order. Only neighbour selection depends on direction. */
final class RouteWalker {
    record Rules(double radius, boolean ignoreHeight, int catchUp, boolean resync, boolean loop, boolean reverse) {}
    enum Outcome { NONE, REACHED, CAUGHT_UP, RESYNCED, LAP, FINISHED }
    record Snapshot(int target, int last, int lap, int reached, int skipped, boolean finished, boolean reverse, int round,
                    long started, long lapMillis, long best, long[] times) {}

    private final RouteBook.Route route;
    private Rules rules;
    private int target, last = -1, candidate = -1;
    private int lap, reached, skipped;
    /** Stops reached since the clock of this lap began. */
    private int round;
    private boolean finished;
    private long started, lapMillis, best;
    private final long[] times = new long[10];

    RouteWalker(RouteBook.Route route, Rules rules) {
        this.route = route;
        this.rules = rules;
        target = first();
    }

    int target() { return target; }
    int behind() { return last; }
    int lap() { return lap; }
    int reached() { return reached; }
    int skipped() { return skipped; }
    boolean finished() { return finished; }
    long lapMillis() { return lapMillis; }
    long bestLapMillis() { return best; }
    long elapsed(long now) { return Math.max(0, now - started); }
    private int size() { return route.stops().size(); }
    private int first() { return rules.reverse() ? size() - 1 : 0; }
    int passed() { return finished ? size() : Math.abs(target - first()); }

    private int offset(int index, int n) {
        int next = index + (rules.reverse() ? -n : n);
        if (rules.loop()) return Math.floorMod(next, size());
        return next < 0 || next >= size() ? -1 : next;
    }

    int ahead(int n) {
        return finished || n >= size() ? -1 : offset(target, n);
    }

    void configure(Rules next) {
        boolean flipped = rules.reverse() != next.reverse();
        rules = next;
        candidate = -1;
        if (last >= 0 && (flipped || finished && rules.loop())) {
            target = offset(last, 1);
            finished = target < 0;
        } else if (flipped && last < 0) target = first();
    }

    static double squared(Vec3 feet, Waypoint w, boolean flat) {
        double dx = feet.x() - (w.x() + 0.5);
        double dy = flat ? 0 : feet.y() - w.y();
        double dz = feet.z() - (w.z() + 0.5);
        return dx * dx + dy * dy + dz * dz;
    }

    private double squared(Vec3 feet, int i) {
        return squared(feet, route.stops().get(i).waypoint(), rules.ignoreHeight());
    }

    double distance(Vec3 feet) {
        return finished ? Double.NaN : Math.sqrt(squared(feet, target));
    }

    void start(Vec3 feet, boolean nearest) {
        target = first();
        last = candidate = -1;
        finished = false;
        lap = reached = skipped = round = 0;
        started = lapMillis = best = 0;
        if (nearest) {
            double min = squared(feet, target);
            for (int i = 0; i < size(); i++) {
                double d = squared(feet, i);
                if (d < min) {
                    min = d;
                    target = i;
                }
            }
        }
    }

    /** Heads for the stop at this index without counting anything as walked. */
    void aim(int index) {
        target = index;
        candidate = -1;
        finished = false;
    }

    boolean jump(int number) {
        for (int i = 0; i < size(); i++) {
            if (route.stops().get(i).number() >= number) {
                target = i;
                candidate = -1;
                finished = false;
                return true;
            }
        }
        return false;
    }

    /** Moves the target without counting it as walked. False at the end of a route that does not loop. */
    boolean move(int steps) {
        // From the end, one step back is the last stop itself.
        int next = finished ? steps < 0 ? offset(last, steps + 1) : -1 : offset(target, steps);
        if (next < 0) return false;
        target = next;
        candidate = -1;
        finished = false;
        return true;
    }

    Outcome sample(Vec3 feet, long now) {
        for (int n = 0; n <= rules.catchUp(); n++) {
            int i = ahead(n);
            if (i < 0 || n > 0 && i == last) break;
            if (squared(feet, i) <= rules.radius() * rules.radius()) {
                skipped += n;
                return reach(i, now, n == 0 ? Outcome.REACHED : Outcome.CAUGHT_UP);
            }
        }
        return Outcome.NONE;
    }

    /** Still at the stop reached last: going back to one before it would make two close stops answer in turns. */
    boolean atLast(Vec3 feet) { return last >= 0 && squared(feet, last) <= rules.radius() * rules.radius(); }

    /** Called only on a slow check after a miss on the fast path. */
    Outcome resync(Vec3 feet, long now) {
        if (!rules.resync()) return Outcome.NONE;
        int nearest = -1;
        double min = rules.radius() * rules.radius();
        for (int i = 0; i < size(); i++) {
            if (i == last) continue;
            double d = squared(feet, i);
            if (d <= min) {
                nearest = i;
                min = d;
            }
        }
        if (nearest >= 0 && candidate >= 0 && along(nearest)) return reach(nearest, now, Outcome.RESYNCED);
        candidate = nearest;
        return Outcome.NONE;
    }

    /** The same stop as on the last check, or one a little further: a runner passes close stops between two checks. */
    private boolean along(int nearest) {
        if (nearest == candidate) return true;
        for (int n = 1; n <= rules.catchUp(); n++) if (offset(candidate, n) == nearest) return true;
        return false;
    }

    /** A skip took the last or the first stop. Most of the round was walked, else the player only turned back. */
    private boolean wrapped(int index) {
        return last >= 0 && target == offset(last, 1) && round * 3 > size() * 2
                && (target == first() || Math.abs(index - first()) < Math.abs(target - first()));
    }

    private Outcome reach(int index, long now, Outcome how) {
        candidate = -1;
        boolean again = !rules.loop() && index == first() && last == size() - 1 - first();
        if (reached == 0 || again) {
            started = now;
            round = 0;
        }
        // Only crossing the wrap counts. A backward re-sync to the start is not a lap.
        else if (rules.loop() && how != Outcome.RESYNCED
                && (index == first() && last == offset(first(), -1) || wrapped(index))) {
            lapMillis = elapsed(now);
            if (lap++ == 0 || lapMillis < best) best = lapMillis;
            started = now;
            round = 0;
            how = Outcome.LAP;
        }
        round++;
        times[reached++ % times.length] = now;
        last = index;
        target = offset(index, 1);
        finished = target < 0;
        return finished ? Outcome.FINISHED : how;
    }

    OptionalDouble stopsPerMinute(long now) {
        double pace = paceOrZero(now);
        return pace == 0 ? OptionalDouble.empty() : OptionalDouble.of(pace);
    }

    // Keep the periodic HUD check primitive, even after the timing window fills.
    double paceOrZero(long now) {
        int count = Math.min(reached, times.length);
        if (count < 3) return 0;
        long span = now - times[(reached - count) % times.length];
        return span <= 0 ? 0 : 60000.0 * (count - 1) / span;
    }

    Snapshot snapshot() {
        return new Snapshot(target, last, lap, reached, skipped, finished, rules.reverse(), round,
                started, lapMillis, best, times.clone());
    }

    /** Goes on where {@code old} was after stops were added or removed: their numbers stay, their places move. */
    void take(RouteWalker old) {
        restore(old.snapshot());
        if (old.last >= 0) last = nearest(old.number(old.last), !rules.reverse(), -1);
        if (!finished) target = nearest(old.number(old.target), rules.reverse(), rules.loop() ? first() : size() - 1 - first());
    }

    private int number(int index) { return route.stops().get(index).number(); }

    /** The stop with this number, or the closest one below or above it. */
    private int nearest(int number, boolean below, int none) {
        for (int n = 0; n < size(); n++) {
            int i = below ? size() - 1 - n : n;
            if (below ? number(i) <= number : number(i) >= number) return i;
        }
        return none;
    }

    void restore(Snapshot s) {
        target = Math.min(size() - 1, s.target());
        last = Math.min(size() - 1, s.last());
        lap = s.lap();
        reached = s.reached();
        skipped = s.skipped();
        finished = s.finished();
        round = s.round();
        started = s.started();
        lapMillis = s.lapMillis();
        best = s.best();
        System.arraycopy(s.times(), 0, times, 0, times.length);
        candidate = -1;
        if (last >= 0 && (s.reverse() != rules.reverse() || finished && rules.loop())) {
            target = offset(last, 1);
            finished = target < 0;
        }
    }
}
