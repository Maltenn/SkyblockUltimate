package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import java.util.List;

/**
 * Where the dots of a guide line lie: about one for every block, on the ground, solid where the player walked and
 * hollow where the way comes with the mod. They are counted from the far end of each step, so they lie still while the
 * player walks along them and the steps behind go.
 */
public final class GuideDots {
    /** Blocks between two dots, and how close two may come where steps meet. */
    private static final double APART = 1, CLOSE = .5;
    /** Dots this close to the far end fade, down to this share. */
    private static final double FADING = 4, FAINTEST = .25;
    /** The open part of a dashed step at each end: a share of it, and no more than this many blocks. */
    private static final double OPEN = .2, OPEN_MOST = .25;

    /** The top of the ground at a place, or the asked height where nobody knows. */
    @FunctionalInterface
    public interface Floor {
        double top(double x, double y, double z);
    }

    /** Four numbers for every dot: x, y and z on the ground, and how strong it is, below 0 for a hollow one. */
    private double[] dots = new double[4 * 64];
    private int count;

    public int count() {
        return count;
    }

    public double x(int i) {
        return dots[4 * i];
    }

    public double y(int i) {
        return dots[4 * i + 1];
    }

    public double z(int i) {
        return dots[4 * i + 2];
    }

    /** 0 to 1. */
    public double strength(int i) {
        return Math.abs(dots[4 * i + 3]);
    }

    /** Not walked by this player. */
    public boolean hollow(int i) {
        return dots[4 * i + 3] < 0;
    }

    /** Whether this shape is a step that dots stand for; a leap goes through the air and stays a line. */
    public static boolean step(Shape shape) {
        return shape instanceof Shape.Line line && line.ground() != null && line.ground() != Ground.LEAP;
    }

    /**
     * Lays the dots along the steps from {@code from} up to {@code to} of a group's shapes.
     * @param lift how far the lines run above the ground
     * @param last whether the way ends here, so that its last dots fade
     */
    public void lay(List<Shape> shapes, int from, int to, double lift, boolean last, Floor floor) {
        count = 0;
        double length = 0;
        for (int i = from; i < to; i++) {
            var line = (Shape.Line) shapes.get(i);
            length += line.from().distanceTo(line.to());
        }
        double before = 0;
        for (int i = from; i < to; i++) {
            var line = (Shape.Line) shapes.get(i);
            double step = line.from().distanceTo(line.to());
            double rest = length - before - step;
            for (int k = Math.max(0, (int) Math.ceil((step - CLOSE) / APART) - 1); k >= 0; k--) {
                put(line.to(), line.from(), step == 0 ? 0 : k * APART / step, lift, line.ground() == Ground.MAPPED,
                        last ? Math.clamp((rest + k * APART) / FADING, FAINTEST, 1) : 1, floor);
            }
            before += step;
        }
    }

    /** From just in front of the player to where the way begins, counted from there. */
    public void lead(Vec3 feet, Vec3 first, double lift, boolean hollow, Floor floor) {
        count = 0;
        double far = Math.hypot(first.x() - feet.x(), first.z() - feet.z());
        for (int k = (int) Math.min(far - 1, 47); k >= 0; k--) {
            put(first, new Vec3(feet.x(), feet.y() + lift, feet.z()), far == 0 ? 0 : k / far, lift, hollow, 1, floor);
        }
    }

    private void put(Vec3 at, Vec3 towards, double t, double lift, boolean hollow, double strength, Floor floor) {
        double x = at.x() + (towards.x() - at.x()) * t, z = at.z() + (towards.z() - at.z()) * t;
        if (count > 0) {
            double dx = x - x(count - 1), dz = z - z(count - 1);
            if (dx * dx + dz * dz < CLOSE * CLOSE) return;
        }
        if (4 * count == dots.length) dots = java.util.Arrays.copyOf(dots, 2 * dots.length);
        // On a step up or down the ground is that of the nearer end, not the slope between.
        double y = (t < .5 ? at.y() : towards.y()) - lift;
        dots[4 * count] = x;
        dots[4 * count + 1] = floor.top(x, y, z);
        dots[4 * count + 2] = z;
        dots[4 * count++ + 3] = hollow ? -strength : strength;
    }

    /** The step as a line: open at both ends where the player has not walked, so a row of them is dashed. */
    public static Shape.Line dash(Shape.Line line) {
        if (line.ground() != Ground.MAPPED) return line;
        double step = line.from().distanceTo(line.to());
        double open = step == 0 ? 0 : Math.min(OPEN, OPEN_MOST / step);
        return new Shape.Line(between(line.from(), line.to(), open), between(line.from(), line.to(), 1 - open), line.argb(),
                line.throughWalls());
    }

    private static Vec3 between(Vec3 a, Vec3 b, double t) {
        return a.add((b.x() - a.x()) * t, (b.y() - a.y()) * t, (b.z() - a.z()) * t);
    }
}
