package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * What a scrolled list still has to travel on screen after the wheel turned: the list itself is at its new
 * place at once (clicks land there), its picture follows within about a tenth of a second. Turning on adds
 * to what is left, so a fast wheel is one movement.
 */
public final class Glide {
    /** The time in which all but a third of the way is done. */
    static final double PULL_MS = 38;
    private static final float REST = 0.5f;

    private float left;
    private double at = Double.NaN;

    /** The content moved by {@code by} pixels; its picture never trails further than {@code most}. */
    public void moved(float by, float most) {
        left = Math.clamp(left + by, -most, most);
    }

    /** Stands still at the place it is scrolled to. */
    public void stop() {
        left = 0;
        at = Double.NaN;
    }

    /** How far the picture is from its place now; 0 at rest. Call once per frame that paints. */
    public float left(AnimationClock clock) {
        if (left == 0) {
            return 0;
        }
        double now = clock.now();
        double passed = Double.isNaN(at) ? 0 : now - at;
        at = now;
        left *= (float) Math.exp(-passed / PULL_MS);
        if (Math.abs(left) < REST || clock.reducedMotion()) {
            stop();
        }
        return left;
    }
}
