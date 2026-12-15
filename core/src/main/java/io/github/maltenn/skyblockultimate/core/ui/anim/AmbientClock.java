package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * The one clock behind every ambient colour loop (design-language.md section 7.1): all drifting
 * accents read the same phase, so they move as one colour. It runs on {@link AnimationClock} time
 * but keeps its own position, so a pause holds the loop where it is instead of jumping, and it is
 * evaluated in 50 ms steps (20 Hz, the client tick rate): a step is well under one 8-bit colour
 * level per frame and repaints nothing in between.
 *
 * <p>The loops stop at phase 0 (the static round 1 look) when Ambient motion is off or the clock
 * has Reduce motion on, and hold while the window is unfocused or the frame rate is low.
 */
public final class AmbientClock {
    /** Loops advance in steps of this many milliseconds. */
    public static final double STEP_MS = 50;
    /** The signature gradient's default period ({@code drift_period}). */
    public static final double DRIFT_PERIOD_MS = 10_000;

    private final AnimationClock clock;
    private double lastNow = Double.NaN;
    private double elapsedMs;
    private boolean enabled = true;
    private boolean paused;
    private double periodMs = DRIFT_PERIOD_MS;

    public AmbientClock(AnimationClock clock) {
        this.clock = clock;
    }

    /** Ambient motion (the Appearance switch, default on). */
    public void setEnabled(boolean value) {
        enabled = value;
    }

    public boolean enabled() {
        return enabled;
    }

    /** Holds the loops where they are, for example while the window is unfocused. */
    public void setPaused(boolean value) {
        paused = value;
    }

    public void setPeriodMs(double value) {
        periodMs = value > 0 ? value : DRIFT_PERIOD_MS;
    }

    /** Whether the loops move at all: Ambient motion on and Reduce motion off. */
    public boolean running() {
        return enabled && !clock.reducedMotion();
    }

    /** Follows the animation clock; call once per frame after it advanced. */
    public void update() {
        double now = clock.now();
        if (!Double.isNaN(lastNow) && running() && !paused) {
            elapsedMs += now - lastNow;
        }
        lastNow = now;
    }

    /** Milliseconds the loops have run, in whole 50 ms steps. */
    public double time() {
        return Math.floor(elapsedMs / STEP_MS) * STEP_MS;
    }

    /** The drift of the signature gradient, -1 to 1: a sine of the shared phase, 0 when stopped. */
    public float drift() {
        if (!running()) {
            return 0;
        }
        return (float) Math.sin(2 * Math.PI * time() / periodMs);
    }
}
