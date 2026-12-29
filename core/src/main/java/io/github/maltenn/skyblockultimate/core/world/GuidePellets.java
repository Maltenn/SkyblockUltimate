package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * A guide line as small dots in the air that the player picks up by walking over them. They keep their places while the
 * way is worked out again behind and ahead of the player, and one that was picked up does not come back under their feet.
 *
 * <p>Every frame: {@link #offer} each stretch of a way, {@link #lead} for the piece from the player to it, then
 * {@link #finish}. Client thread only.
 */
public final class GuidePellets {
    /** Blocks between two, how far from the player a new one may appear, and from a place where one was picked up. */
    private static final double APART = 1.75, APPEARS = 2, EATEN = 1.2;
    /** How near the player picks one up: along the ground, below the feet and above them. */
    private static final double REACH = 1.1, BELOW = 1.5, ABOVE = 2.4;
    /** One the way has passed counts too when it is this near: nobody walks exactly on the line. */
    private static final double PASSED = 2.2;
    /** Blocks beside the piece from the player to the way that still belong to it. */
    private static final double BESIDE = 1.3;
    /** The same dot after the way was laid again. */
    private static final double SAME = .35, SAME_HIGH = 1.2, SAME_CLIMB = .45;
    /** A place is forgotten after this long once the player is away from it, or at once from afar. */
    private static final double FORGET_MS = 30_000, FORGET_NEAR = 8, FORGET_FAR = 32;
    /** How long a dot takes to reach the player and to grow when it is new. */
    public static final double FLIGHT_MS = 170, GROW_MS = 160;
    private static final int LED = -1;

    /** One dot. Its place is on the ground, or at foot height on a climb. */
    public static final class Pellet {
        double x, y, z, strength, born;
        boolean climb, hollow, throughWalls;
        int argb;
        /** Which offer it belongs to, or {@link #LED} between the player and the way. */
        private int offer;
        private boolean seen;

        public double x() { return x; }
        public double y() { return y; }
        public double z() { return z; }
        public double strength() { return strength; }
        public boolean climb() { return climb; }
        public boolean hollow() { return hollow; }
        public boolean throughWalls() { return throughWalls; }
        public int argb() { return argb; }

        /** 0 when it appears, 1 when it has its size. */
        public double grown(double ms) {
            return Math.clamp((ms - born) / GROW_MS, 0, 1);
        }

        /** After it was picked up: 0 where it was, 1 at the player. */
        public double flown(double ms) {
            return Math.clamp((ms - born) / FLIGHT_MS, 0, 1);
        }
    }

    private record Offer(GuideDots dots, int version) {}

    private record Gone(double x, double y, double z, double ms) {}

    private final List<Pellet> pellets = new ArrayList<>(), flying = new ArrayList<>();
    private final List<Gone> eaten = new ArrayList<>();
    private List<Offer> offers = new ArrayList<>(), before = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();
    private final List<Boolean> walls = new ArrayList<>();
    private GuideDots lead;
    private Vec3 leadTo;
    private int leadColor;
    private boolean leadWalls;

    /** The dots still to pick up. */
    public List<Pellet> pellets() {
        return pellets;
    }

    /** Those on their way to the player. */
    public List<Pellet> flying() {
        return flying;
    }

    /** Whether nothing is drawn and nothing was offered: {@link #finish} can be left out. */
    public boolean idle() {
        return pellets.isEmpty() && flying.isEmpty() && offers.isEmpty() && lead == null;
    }

    /** A stretch of a way in this frame. */
    public void offer(GuideDots dots, int argb, boolean throughWalls) {
        offers.add(new Offer(dots, dots.version()));
        colors.add(argb);
        walls.add(throughWalls);
    }

    /** The piece from the player to where the way begins, on known ground. */
    public void lead(GuideDots dots, Vec3 to, int argb, boolean throughWalls) {
        lead = dots;
        leadTo = to;
        leadColor = argb;
        leadWalls = throughWalls;
    }

    /** Another place or another look: no dot is left, and none counts as picked up. */
    public void clear() {
        pellets.clear();
        flying.clear();
        eaten.clear();
        offers.clear();
        before.clear();
        colors.clear();
        walls.clear();
        lead = null;
    }

    /**
     * Picks up what the player reached and brings the dots in line with what was offered.
     *
     * @param ms a steady clock
     * @return how many were picked up in this frame
     */
    public int finish(Vec3 feet, double ms) {
        flying.removeIf(p -> p.flown(ms) >= 1);
        eaten.removeIf(g -> {
            double far = Math.sqrt(square(g.x - feet.x(), g.y - feet.y(), g.z - feet.z()));
            return far > FORGET_FAR || far > FORGET_NEAR && ms - g.ms > FORGET_MS;
        });
        int picked = 0;
        for (int i = pellets.size() - 1; i >= 0; i--) {
            Pellet p = pellets.get(i);
            double high = p.y - feet.y();
            if (square(p.x - feet.x(), 0, p.z - feet.z()) < REACH * REACH && high > -BELOW && high < ABOVE) {
                pick(i, ms);
                picked++;
            }
        }
        if (!offers.equals(before)) match();
        for (int i = pellets.size() - 1; i >= 0; i--) {
            Pellet p = pellets.get(i);
            if (p.offer != LED) {
                p.argb = colors.get(p.offer);
                p.throughWalls = walls.get(p.offer);
            } else if (lead != null && beside(feet, leadTo, p)) {
                p.argb = leadColor;
                p.throughWalls = leadWalls;
            } else if (square(p.x - feet.x(), p.y - feet.y(), p.z - feet.z()) < PASSED * PASSED) {
                pick(i, ms);
                picked++;
            } else {
                pellets.remove(i);
            }
        }
        if (!offers.equals(before)) {
            for (int o = 0; o < offers.size(); o++) lay(offers.get(o).dots, o, colors.get(o), walls.get(o), feet, ms);
        }
        if (lead != null) lay(lead, LED, leadColor, leadWalls, feet, ms);
        var last = before;
        before = offers;
        offers = last;
        offers.clear();
        colors.clear();
        walls.clear();
        lead = null;
        return picked;
    }

    /** Finds the dots again on the way as it is now. */
    private void match() {
        for (int i = 0; i < pellets.size(); i++) pellets.get(i).seen = false;
        for (int o = 0; o < offers.size(); o++) {
            GuideDots dots = offers.get(o).dots;
            for (int d = 0; d < dots.count(); d++) {
                for (int i = 0; i < pellets.size(); i++) {
                    Pellet p = pellets.get(i);
                    if (p.seen || square(p.x - dots.x(d), 0, p.z - dots.z(d)) > SAME * SAME
                            || Math.abs(p.y - dots.y(d)) > (dots.climb(d) ? SAME_CLIMB : SAME_HIGH)) continue;
                    p.seen = true;
                    p.offer = o;
                    p.y = dots.y(d);
                    p.strength = dots.strength(d);
                    p.hollow = dots.hollow(d);
                    p.climb = dots.climb(d);
                    break;
                }
            }
        }
        for (int i = 0; i < pellets.size(); i++) {
            if (!pellets.get(i).seen) pellets.get(i).offer = LED;
        }
    }

    private void lay(GuideDots dots, int offer, int argb, boolean throughWalls, Vec3 feet, double ms) {
        for (int d = 0; d < dots.count(); d++) {
            double x = dots.x(d), y = dots.y(d), z = dots.z(d);
            if (square(x - feet.x(), y - feet.y(), z - feet.z()) < APPEARS * APPEARS || taken(x, y, z)) continue;
            Pellet p = new Pellet();
            p.x = x;
            p.y = y;
            p.z = z;
            p.strength = dots.strength(d);
            p.hollow = dots.hollow(d);
            p.climb = dots.climb(d);
            p.argb = argb;
            p.throughWalls = throughWalls;
            p.offer = offer;
            p.born = ms;
            pellets.add(p);
        }
    }

    private boolean taken(double x, double y, double z) {
        for (int i = 0; i < pellets.size(); i++) {
            Pellet p = pellets.get(i);
            if (square(p.x - x, p.y - y, p.z - z) < APART * APART) return true;
        }
        for (int i = 0; i < eaten.size(); i++) {
            Gone g = eaten.get(i);
            if (square(g.x - x, g.y - y, g.z - z) < EATEN * EATEN) return true;
        }
        return false;
    }

    private void pick(int i, double ms) {
        Pellet p = pellets.remove(i);
        eaten.add(new Gone(p.x, p.y, p.z, ms));
        p.born = ms;
        flying.add(p);
    }

    /** Whether it lies between the player and the way, seen from above. */
    private static boolean beside(Vec3 a, Vec3 b, Pellet p) {
        double dx = b.x() - a.x(), dz = b.z() - a.z(), length = dx * dx + dz * dz;
        double t = length == 0 ? 0 : Math.clamp(((p.x - a.x()) * dx + (p.z - a.z()) * dz) / length, 0, 1);
        // Right behind the player is passed, not ahead.
        return t > 0 && square(a.x() + t * dx - p.x, 0, a.z() + t * dz - p.z) < BESIDE * BESIDE;
    }

    private static double square(double x, double y, double z) {
        return x * x + y * y + z * z;
    }
}
