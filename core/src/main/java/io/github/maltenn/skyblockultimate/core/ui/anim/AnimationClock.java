package io.github.maltenn.skyblockultimate.core.ui.anim;

import java.util.Objects;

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
    private boolean reducedMotion;
    private boolean held;
    private MotionStyle style = MotionStyle.SLIDE;

    /** Advances to the given {@link System#nanoTime()} reading. */
    public void advanceTo(long nanos) {
        if (lastNanos != Long.MIN_VALUE && !held) {
            nowMs += Math.max(0, Math.min(MAX_STEP_MS, (nanos - lastNanos) / 1e6));
        }
        lastNanos = nanos;
    }

    /** Stops following the real clock, so a test can step an animation frame by frame. */
    public void hold(boolean value) {
        held = value;
    }

    /** Advances by a fixed amount, for tests. */
    public void advanceMillis(double ms) {
        nowMs += Math.max(0, Math.min(MAX_STEP_MS, ms));
    }

    /** UI time in milliseconds since the clock started. */
    public double now() {
        return nowMs;
    }

    public boolean reducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean value) {
        reducedMotion = value;
    }

    /** How things move on this clock: the player's choice, asked by everything that arrives, leaves or settles. */
    public MotionStyle style() {
        return style;
    }

    public void setStyle(MotionStyle value) {
        style = Objects.requireNonNull(value);
    }

    /** Moves as another clock does: a screen with a time of its own follows the HUD's comfort settings. */
    public void follow(AnimationClock other) {
        reducedMotion = other.reducedMotion;
        style = other.style;
    }
}
