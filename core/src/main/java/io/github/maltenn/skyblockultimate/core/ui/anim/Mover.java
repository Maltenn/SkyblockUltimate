package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * A value on a damped spring, solved exactly for the time that has passed instead of stepped once
 * per frame: it reads the same at 30 and at 240 frames a second, costs a few multiplications, and
 * allocates nothing. Changing the target mid-way keeps both the place and the speed, so a control
 * that is pressed again while it still moves never jumps.
 *
 * <p>The spring is described by what the player sees: how long until it rests, and how far it
 * shoots past the target (0: not at all, 0.1: a tenth of the way). With reduced motion on it is
 * always at its target. How long and how far past really is up to the clock's {@link MotionStyle}: callers
 * give what the calm motion does.
 */
public final class Mover {
    /** What is left of the way when the spring is called at rest. */
    private static final double REST = 0.01;
    /** {@code (1 + x) e^-x = REST} for the critically damped case. */
    private static final double CRITICAL_REST = 6.64;

    private final AnimationClock clock;
    private float target;
    private double start;
    private double settleMs;
    /** Offset from the target and speed (per millisecond) when the target was last set. */
    private double offset;
    private double speed;
    /** Decay rate and swing rate per millisecond; a swing of 0 is critical damping. */
    private double decay;
    private double swing;

    public Mover(AnimationClock clock, float initial) {
        this.clock = clock;
        this.target = initial;
    }

    /**
     * Heads for {@code value}. The same target again changes nothing.
     *
     * @param ms how long until it rests there
     * @param overshoot how far it passes the target, as a part of the way (0 to 0.5)
     */
    public void to(float value, double ms, float overshoot) {
        if (value == target) {
            return;
        }
        double at = value();
        double v = velocity();
        target = value;
        if (ms <= 0 || clock.reducedMotion()) {
            settleMs = 0;
            return;
        }
        ms = clock.style().ms(ms);
        overshoot = clock.style().overshoot(overshoot);
        start = clock.now();
        settleMs = ms;
        offset = at - value;
        speed = v;
        if (overshoot <= 0) {
            decay = CRITICAL_REST / ms;
            swing = 0;
        } else {
            double log = -Math.log(Math.min(0.5, overshoot));
            double ratio = log / Math.sqrt(Math.PI * Math.PI + log * log);
            decay = -Math.log(REST) / ms;
            swing = decay / ratio * Math.sqrt(1 - ratio * ratio);
        }
    }

    /** Jumps to the value and rests there; a following {@link #to} springs away from it. */
    public void snap(float value) {
        target = value;
        settleMs = 0;
    }

    public float value() {
        double t = clock.now() - start;
        if (t >= settleMs || clock.reducedMotion()) {
            return target;
        }
        double fall = Math.exp(-decay * t);
        double b = speed + decay * offset;
        double x = swing == 0 ? offset + b * t : offset * Math.cos(swing * t) + b / swing * Math.sin(swing * t);
        return (float) (target + fall * x);
    }

    /** Speed now, per millisecond. */
    public float velocity() {
        double t = clock.now() - start;
        if (t >= settleMs || clock.reducedMotion()) {
            return 0;
        }
        double fall = Math.exp(-decay * t);
        double b = speed + decay * offset;
        if (swing == 0) {
            return (float) (fall * (b - decay * (offset + b * t)));
        }
        double cos = Math.cos(swing * t);
        double sin = Math.sin(swing * t);
        return (float) (fall * ((b - decay * offset) * cos - (decay * b / swing + swing * offset) * sin));
    }

    public float target() {
        return target;
    }

    public boolean moving() {
        return clock.now() - start < settleMs && !clock.reducedMotion();
    }
}
