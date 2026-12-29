package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * How far something has arrived that is drawn only while it is wanted, such as the tab list or a panel
 * beside a menu: ask {@link #of} in every frame that draws it. A pause longer than {@link #GONE_MS} means
 * it was gone, and the next time it arrives again. No allocation.
 */
public final class Arrival {
    static final double GONE_MS = 150;

    private double since = Double.NEGATIVE_INFINITY;
    private double last = Double.NEGATIVE_INFINITY;

    /** 0 (just starting) to 1 (at rest), eased; always 1 with reduced motion. */
    public float of(AnimationClock clock, double ms) {
        return Easing.EASE_OUT.apply(time(clock, ms));
    }

    /** As {@link #of}, not eased, in the time the clock's style takes for {@code ms}: for {@link MotionStyle#way}. */
    public float time(AnimationClock clock, double ms) {
        double now = clock.now();
        if (now - last > GONE_MS) {
            since = now;
        }
        last = now;
        if (clock.reducedMotion() || ms <= 0) {
            return 1;
        }
        return (float) Math.clamp((now - since) / clock.style().ms(ms), 0, 1);
    }

    /** Starts over with the next frame, as if it had been gone. */
    public void again() {
        last = Double.NEGATIVE_INFINITY;
    }
}
