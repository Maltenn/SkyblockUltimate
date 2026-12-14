package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * A number that moves to a target over a fixed time along an easing curve. Retargeting mid-way
 * starts from where it is now, so an interrupted animation never jumps. Use for paint properties
 * (opacity, colour, offset), not for layout.
 */
public final class Tween {
    private final AnimationClock clock;
    private float from;
    private float to;
    private double start;
    private double duration;
    private Easing easing = Easing.EASE_OUT;

    public Tween(AnimationClock clock, float initial) {
        this.clock = clock;
        this.from = initial;
        this.to = initial;
    }

    public void animateTo(float target, double durationMs, Easing curve) {
        if (target == to) {
            return;
        }
        from = value();
        to = target;
        start = clock.now();
        duration = clock.reducedMotion() ? 0 : Math.max(0, durationMs);
        easing = curve;
    }

    /** Jumps to the value without animating. */
    public void set(float value) {
        from = value;
        to = value;
        duration = 0;
    }

    public float value() {
        double elapsed = clock.now() - start;
        if (duration <= 0 || elapsed >= duration) {
            return to;
        }
        float t = (float) (elapsed / duration);
        return from + (to - from) * easing.apply(t);
    }

    public float target() {
        return to;
    }

    public boolean isDone() {
        return duration <= 0 || clock.now() - start >= duration;
    }
}
