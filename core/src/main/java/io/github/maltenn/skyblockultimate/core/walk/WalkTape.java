package io.github.maltenn.skyblockultimate.core.walk;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One route in short stretches, each from one stop to the next, so that any of them can be walked again alone. It
 * keeps where the player stood and looked in every tick, and nothing else: no name and no time of day.
 */
public final class WalkTape {
    public static final int GROUND = 1, SNEAKING = 2, WATER = 4;
    /** Nothing to land on in the three blocks below, which tells a gap from a hop on flat ground; and on a ladder. */
    public static final int DEEP = 8, CLIMBING = 16;
    /** A longer step in one tick is a teleport: whoever follows the guide could not walk it. */
    private static final double STEP = 10;
    /** So close to a stop a stretch begins, and so close to its soul one ends. */
    private static final double NEAR = 3, REACH = 8;
    /** The first stop is an open place, not a soul to click. */
    private static final double OPEN = 8;
    /** Five minutes. Nobody needs that long between two souls. */
    private static final int LONGEST = 6_000;

    /** Hundredths of a block and tenths of a degree, {@code tick} from the beginning of the stretch. */
    public record Step(int tick, int x, int y, int z, int yaw, int pitch, int flags) {
        static Step of(int tick, Vec3 feet, Look look, int flags) {
            return new Step(tick, hundredths(feet.x()), hundredths(feet.y()), hundredths(feet.z()),
                    Math.round(look.yaw() * 10), Math.round(look.pitch() * 10), flags);
        }

        private static int hundredths(double blocks) {
            return (int) Math.round(blocks * 100);
        }

        public Vec3 feet() {
            return new Vec3(x / 100.0, y / 100.0, z / 100.0);
        }

        boolean stays(Step next) {
            return x == next.x && y == next.y && z == next.z && yaw == next.yaw && pitch == next.pitch && flags == next.flags;
        }
    }

    /**
     * @param number of the stop it ends at, from 1
     * @param speed the highest Speed while walking, 100 for a new player, 0 when unknown
     */
    public record Stretch(int number, Vec3 from, Vec3 to, int speed, List<Step> steps) {
        public Stretch {
            steps = List.copyOf(steps);
        }

        public int ticks() {
            return steps.isEmpty() ? 0 : steps.getLast().tick();
        }
    }

    /** What a tick changed. */
    public enum Change { NONE, BEGAN, TELEPORTED, TOO_LONG }

    private final List<Vec3> stops;
    private final NavigableMap<Integer, Stretch> done = new TreeMap<>();
    private final List<Step> steps = new ArrayList<>();
    private int next;
    private boolean rolling;
    private int tick, speed;
    private Vec3 last;

    /** @param stops the place to begin, then every soul in order */
    public WalkTape(List<Vec3> stops, Iterable<Stretch> before) {
        this.stops = List.copyOf(stops);
        if (stops.size() < 2) throw new IllegalArgumentException("A route has two stops at least");
        for (Stretch each : before) {
            // Stretches of an older list of souls count only where both ends are still the same.
            int n = each.number();
            if (n >= 1 && n < stops.size() && each.from().equals(stops.get(n - 1)) && each.to().equals(stops.get(n))) done.put(n, each);
        }
    }

    public int length() {
        return stops.size() - 1;
    }

    public NavigableMap<Integer, Stretch> done() {
        return java.util.Collections.unmodifiableNavigableMap(done);
    }

    /** The stretch to walk now, or 0 for none. */
    public int next() {
        return next;
    }

    public boolean rolling() {
        return rolling;
    }

    /** Ticks since this stretch began. */
    public int ticks() {
        return rolling ? tick : 0;
    }

    /** Where to go now: to the soul while it records, else to where the stretch begins. */
    public Optional<Vec3> target() {
        return next == 0 ? Optional.empty() : Optional.of(stops.get(rolling ? next : next - 1));
    }

    /** @param number the stretch to walk, or 0 for the first one that is missing. Returns false when none is left */
    public boolean start(int number) {
        if (number < 0 || number > length()) throw new IllegalArgumentException("Pick a number from 1 to " + length());
        cut();
        next = number > 0 ? number : missing(1);
        return next > 0;
    }

    public void stop() {
        cut();
        next = 0;
    }

    /** Throws away the stretch being walked. It begins again at the stop before it. */
    public void cut() {
        rolling = false;
        steps.clear();
        last = null;
        tick = speed = 0;
    }

    /** Once per tick on the route's island. */
    public Change tick(Vec3 feet, Look look, int flags, int nowSpeed) {
        if (next == 0) return Change.NONE;
        if (!rolling) {
            if (feet.distanceTo(stops.get(next - 1)) > (next == 1 ? OPEN : NEAR)) return Change.NONE;
            begin(feet, look, flags, nowSpeed);
            return Change.BEGAN;
        }
        if (last.distanceTo(feet) > STEP) {
            cut();
            return Change.TELEPORTED;
        }
        if (++tick > LONGEST) {
            cut();
            return Change.TOO_LONG;
        }
        speed = Math.max(speed, nowSpeed);
        last = feet;
        Step step = Step.of(tick, feet, look, flags);
        if (!steps.getLast().stays(step)) steps.add(step);
        return Change.NONE;
    }

    private void begin(Vec3 feet, Look look, int flags, int nowSpeed) {
        cut();
        rolling = true;
        last = feet;
        speed = nowSpeed;
        steps.add(Step.of(0, feet, look, flags));
    }

    /**
     * The player clicked a Fairy Soul. When it is the one this stretch leads to, the stretch is kept and the next
     * missing one begins, at once where it starts from here.
     *
     * @return the finished stretch, or empty for another soul on the way
     */
    public Optional<Stretch> clicked(Vec3 feet, Look look, int flags) {
        if (!rolling || feet.distanceTo(stops.get(next)) > REACH || nearerOther(feet)) return Optional.empty();
        Step end = Step.of(tick, feet, look, flags);
        // The way to the click itself, also when it came between two ticks.
        if (!steps.getLast().stays(end)) steps.add(end);
        var stretch = new Stretch(next, stops.get(next - 1), stops.get(next), speed, steps);
        done.put(next, stretch);
        int after = missing(next + 1);
        boolean onward = after == next + 1;
        int now = speed;
        cut();
        next = after;
        if (onward) begin(feet, look, flags, now);
        return Optional.of(stretch);
    }

    private boolean nearerOther(Vec3 feet) {
        double own = feet.distanceTo(stops.get(next));
        for (int i = 1; i < stops.size(); i++) if (i != next && feet.distanceTo(stops.get(i)) < own) return true;
        return false;
    }

    /** The first missing from here on, then from the beginning, or 0. */
    private int missing(int from) {
        for (int i = from; i <= length(); i++) if (!done.containsKey(i)) return i;
        for (int i = 1; i < Math.min(from, length() + 1); i++) if (!done.containsKey(i)) return i;
        return 0;
    }
}
