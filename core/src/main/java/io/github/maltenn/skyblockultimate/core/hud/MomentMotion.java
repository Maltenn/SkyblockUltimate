package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;

/**
 * How the two moments move (round 17, "Lift" and "Heavy"), by their age in milliseconds. Standing still, for Reduce
 * motion, everything is in its place from the first frame to the last.
 */
public final class MomentMotion {
    private static final double GONE_AT = 2700;
    private static final double GONE_MS = 250;
    /** From the first frame to the last. */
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
     * @param ring 0 to 1 while the ring around the box runs outward, else -1
     * @param flip 0 with the old number, 1 with the new one
     */
    public record Lift(float alpha, float scale, float dy, float ring, float flip, float label) {
        private static final Lift STILL = new Lift(1, 1, 0, -1, 1, 1);
    }

    /**
     * A hit that lands.
     *
     * @param burst 0 to 1 while pixels fly off, else -1
     */
    public record Heavy(float alpha, float scale, float dy, float burst, float label) {
        private static final Heavy STILL = new Heavy(1, 1, 0, -1, 1);
    }

    public static Lift lift(double age, boolean still) {
        if (still) {
            return Lift.STILL;
        }
        float in = LIFT.apply(part(age, 0, 420));
        float gone = part(age, GONE_AT, GONE_MS);
        return new Lift(Math.clamp(in, 0, 1) * (1 - gone), 1 - 0.45f * (1 - in), 34 * (1 - in) - 4 * gone,
                running(age, 300, 500, RING), FLIP.apply(part(age, 420, 300)), part(age, 500, 200));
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
