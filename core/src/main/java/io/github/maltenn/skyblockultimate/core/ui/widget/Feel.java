package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;

/**
 * How a blocky control answers the pointer (round 8): its face rises a pixel under it, sinks a
 * pixel the moment it is pressed, and springs back when let go. {@link #offset} is where the face
 * is now, for {@link Surfaces#control}; the control's own bounds never move.
 */
public final class Feel {
    private final Mover y;
    private final Mover light;
    private final AnimationClock clock;
    private boolean down;
    private double downAt = Double.NEGATIVE_INFINITY;

    public Feel(AnimationClock clock) {
        this.clock = clock;
        this.y = new Mover(clock, 0);
        this.light = new Mover(clock, 0);
    }

    /** Pressed, by the pointer or a key: the face is down in this very frame. */
    public void press() {
        down = true;
        downAt = clock.now();
        y.snap(1);
    }

    public void release() {
        down = false;
    }

    /** Pressed and let go at once, as a key does. */
    public void tap() {
        press();
        release();
    }

    /**
     * Follows the pointer; call once when painting.
     *
     * @return true while something still moves, so the screen paints again
     */
    public boolean update(boolean hovered) {
        light.to(hovered ? 1 : 0, Motion.HOVER_MS, 0);
        // A tap shorter than this would be over before a slow frame showed it.
        boolean held = down || !clock.reducedMotion() && clock.now() - downAt < 40;
        if (held) {
            y.snap(1);
        } else if (hovered) {
            y.to(-1, y.value() > 0 ? Motion.RELEASE_MS : Motion.HOVER_MS, Motion.SNAP);
        } else {
            y.to(0, Motion.RELEASE_MS, Motion.SNAP);
        }
        return y.moving() || light.moving() || held && !down;
    }

    /** Where the face is: 1 pressed in, 0 at rest, -1 raised under the pointer. */
    public float offset(boolean pixel) {
        return Motion.px(y.value(), pixel);
    }

    /** How lit the face is by the pointer, 0 to 1. */
    public float light() {
        return Math.max(0, Math.min(1, light.value()));
    }

    /** Whether the face shows its pressed side (the bevel turned over). */
    public boolean pressed() {
        return y.value() > 0.5f;
    }
}
