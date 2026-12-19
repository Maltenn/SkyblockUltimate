package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * UI time. Advanced once per frame from the real clock, with each step clamped so that a lag spike
 * or a paused game does not make animations jump. Animations read {@link #now()} and never count
 * frames or ticks. With reduced motion on, every animation finishes at once.
 */
public final class AnimationClock {
    /** Longest step taken in one frame, in milliseconds. */
    public static final double MAX_STEP_MS = 100;

    private double nowMs;
    private long lastNanos = Long.MIN_VALUE;
    private double lastStepMs;
    private boolean reducedMotion;
    private boolean held;

    /** Advances to the given {@link System#nanoTime()} reading. */
    public void advanceTo(long nanos) {
        if (lastNanos != Long.MIN_VALUE && !held) {
            lastStepMs = Math.max(0, Math.min(MAX_STEP_MS, (nanos - lastNanos) / 1e6));
            nowMs += lastStepMs;
        }
        lastNanos = nanos;
    }

    /** Stops following the real clock, so a test can step an animation frame by frame. */
    public void hold(boolean value) {
        held = value;
    }

    /** Advances by a fixed amount, for tests. */
    public void advanceMillis(double ms) {
        lastStepMs = Math.max(0, Math.min(MAX_STEP_MS, ms));
        nowMs += lastStepMs;
    }

    /** UI time in milliseconds since the clock started. */
    public double now() {
        return nowMs;
    }

    /** Length of the last step in seconds, for physics such as springs. */
    public float stepSeconds() {
        return (float) (lastStepMs / 1000);
    }

    public boolean reducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean value) {
        reducedMotion = value;
    }
}
