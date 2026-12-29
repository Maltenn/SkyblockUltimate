package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;

/**
 * How the two moments move (round 17, "Lift" and "Heavy"), by their age in milliseconds. Standing still, for Reduce
 * motion, everything is in its place from the first frame to the last.
 */
public final class MomentMotion {
    private static final double GONE_AT = 2700;
    private static final double GONE_MS = 250;
    /** A hit from the first frame to the last; a level has the length of its {@link LevelGrowth}. */
    public static final double LENGTH_MS = GONE_AT + GONE_MS;
    private static final Easing LIFT = Easing.cubicBezier(0.2f, 1.35f, 0.4f, 1);
    private static final Easing FLIP = Easing.cubicBezier(0.2f, 0.9f, 0.2f, 1);
    private static final Easing RING = Easing.cubicBezier(0.1f, 0.7f, 0.3f, 1);
    private static final Easing SLAM = Easing.cubicBezier(0.6f, 0, 0.9f, 0.4f);
    private static final Easing BURST = Easing.cubicBezier(0.1f, 0.7f, 0.4f, 1);

    private MomentMotion() {
    }

    /**
     * A level that grows out of the experience bar.
     *
     * @param dy how far below its place, in GUI pixels
     * @param flip 0 with the old number, 1 with the new one
     */
    public record Lift(float alpha, float scale, float dy, float flip, float label) {
        private static final Lift STILL = new Lift(1, 1, 0, 1, 1);
    }

    /**
     * The highest level: small blocks light up one by one, run together, and the number lands on them.
     *
     * @param lit how many tenths of the row are lit, 0 to 1
     * @param pull 0 with the blocks in their row, 1 together
     * @param box how much there is of the box, 0 before the blow
     * @param flash 1 at the blow, then falling to 0
     * @param line 0 to 1 while a line runs out to both sides
     * @param shine 0 to 1 while light runs over the box, else -1
     */
    public record Peak(float alpha, float lit, float pull, float box, float scale, float dy, float flash, float line,
            float label, float shine) {
        private static final Peak STILL = new Peak(1, 1, 1, 1, 1, 0, 0, 1, 1, -1);
    }

    /**
     * A hit that lands.
     *
     * @param burst 0 to 1 while pixels fly off, else -1
     */
    public record Heavy(float alpha, float scale, float dy, float burst, float label) {
        private static final Heavy STILL = new Heavy(1, 1, 0, -1, 1);
    }

    /** When the rings and pixels of a level fly, and the second time for a level that ends a ten. */
    public static final double BURST_AT = 300;
    public static final double AGAIN_AT = 820;
    /** When the number of the highest level lands. */
    public static final double PEAK_AT = 1180;
    private static final double RING_MS = 560;

    public static Lift lift(double age, boolean still, LevelGrowth growth) {
        if (still) {
            return Lift.STILL;
        }
        float in = LIFT.apply(part(age, 0, 420));
        float gone = part(age, growth.length() - GONE_MS, GONE_MS);
        // A level that ends a ten beats once more.
        float beat = growth.step() == 0 ? 0 : 0.09f * growth.step() * (float) Math.sin(Math.PI * part(age, AGAIN_AT - 60, 300));
        return new Lift(Math.clamp(in, 0, 1) * (1 - gone), 1 - 0.45f * (1 - in) + beat, 34 * (1 - in) - 4 * gone,
                FLIP.apply(part(age, 420, 300)), part(age, 500, 200));
    }

    /** Ring {@code i} of a level or of the highest one: 0 to 1 while it runs outward, else -1. */
    public static float ring(double age, int i, LevelGrowth growth) {
        double from = growth.peak() ? PEAK_AT + 150 * i : i > 0 && growth.step() > 0 ? AGAIN_AT + 130 * (i - 1) : BURST_AT + 150 * i;
        return running(age, from, RING_MS + 200 * growth.heat(), RING);
    }

    public static Peak peak(double age, boolean still) {
        if (still) {
            return Peak.STILL;
        }
        float in = SLAM.apply(part(age, PEAK_AT - 200, 200));
        float gone = part(age, LevelGrowth.PEAK_MS - 350, 350);
        float thud = part(age, PEAK_AT, 260);
        float dy = age < PEAK_AT || thud >= 1 ? 0 : thud < 0.4f ? 3 - 5 * thud / 0.4f : -2 + 2 * (thud - 0.4f) / 0.6f;
        float shine = running(age, 2000, 520, t -> t);
        return new Peak(1 - gone, part(age, 60, 760), Easing.EASE_IN.apply(part(age, 900, 270)), in, 1 + 1.1f * (1 - in),
                dy - 4 * gone, age < PEAK_AT ? 0 : 1 - part(age, PEAK_AT, 420), RING.apply(part(age, PEAK_AT + 60, 520)),
                part(age, PEAK_AT + 260, 240), shine >= 0 ? shine : running(age, 3300, 520, t -> t));
    }

    public static Heavy heavy(double age, boolean still) {
        if (still) {
            return Heavy.STILL;
        }
        float in = SLAM.apply(part(age, 0, 300));
        float gone = part(age, GONE_AT, GONE_MS);
        float thud = part(age, 300, 220);
        // Down 4 with the blow, back over by 2, then at rest.
        float dy = age < 300 || thud >= 1 ? 0 : thud < 0.4f ? 4 - 6 * thud / 0.4f : -2 + 2 * (thud - 0.4f) / 0.6f;
        return new Heavy(in * (1 - gone), 1 + 1.4f * (1 - in), dy - 4 * gone, running(age, 300, 600, BURST),
                part(age, 400, 200));
    }

    private static float running(double age, double from, double ms, Easing easing) {
        return age < from || age >= from + ms ? -1 : easing.apply(part(age, from, ms));
    }

    private static float part(double age, double from, double ms) {
        return (float) Math.clamp((age - from) / ms, 0, 1);
    }
}
