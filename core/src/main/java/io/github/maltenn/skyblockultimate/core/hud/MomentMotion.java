package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;

/**
 * How the two moments move (rounds 17 and 18), by their age in milliseconds. Standing still, for Reduce
 * motion, everything is in its place from the first frame to the last.
 */
public final class MomentMotion {
    private static final double GONE_AT = 2700;
    private static final double GONE_MS = 250;
    /** A hit from the first frame to the last; a level has the length of its {@link LevelGrowth}. */
    public static final double LENGTH_MS = GONE_AT + GONE_MS;
    private static final Easing FLIP = Easing.cubicBezier(0.2f, 0.9f, 0.2f, 1);
    private static final Easing SLAM = Easing.cubicBezier(0.6f, 0, 0.9f, 0.4f);
    private static final Easing BURST = Easing.cubicBezier(0.1f, 0.7f, 0.4f, 1);

    private MomentMotion() {
    }

    /**
     * A new level.
     *
     * @param in 0 to 1 while it opens
     * @param flip 0 with the old number, 1 with the new one
     * @param count 0 to 1 while the highest level counts the whole way up again
     * @param since milliseconds since the new number stands, less than 0 before
     */
    public record Level(float alpha, float in, float flip, float count, double since) {
        private static final Level STILL = new Level(1, 1, 1, 1, 1e9);
    }

    /**
     * A hit that lands.
     *
     * @param burst 0 to 1 while pixels fly off, else -1
     */
    public record Heavy(float alpha, float scale, float dy, float burst, float label) {
        private static final Heavy STILL = new Heavy(1, 1, 0, -1, 1);
    }

    /** When the new number comes, and when the highest level has counted up to its own. */
    static final double CHANGE_AT = 520;
    static final double PEAK_AT = 1700;
    private static final double FLIP_MS = 300;

    public static Level level(double age, boolean still, LevelGrowth growth) {
        if (still) {
            return Level.STILL;
        }
        double leaves = growth.peak() ? 400 : GONE_MS;
        float gone = part(age, growth.length() - leaves, leaves);
        double at = growth.peak() ? PEAK_AT : CHANGE_AT + FLIP_MS * 0.6;
        return new Level(1 - gone, Easing.EASE_OUT.apply(part(age, 0, 420)),
                growth.peak() ? 1 : FLIP.apply(part(age, CHANGE_AT, FLIP_MS)),
                growth.peak() ? Easing.EASE_IN_OUT.apply(part(age, 260, PEAK_AT - 260)) : 1, age - at);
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
