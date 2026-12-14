package io.github.maltenn.skyblockultimate.core.ui.anim;

/**
 * A damped spring that follows a moving target and keeps its speed when the target changes, which
 * easing curves cannot. Used for dragging and snapping in the HUD editor. Critically damped by
 * default: it arrives as fast as it can without overshooting.
 */
public final class Spring {
    private static final float MAX_SUBSTEP = 1 / 240f;
    private static final float REST_DISTANCE = 0.01f;
    private static final float REST_SPEED = 0.01f;

    private final float stiffness;
    private final float damping;
    private float position;
    private float velocity;
    private float target;

    /**
     * @param stiffness pull towards the target, per second squared (around 300 feels snappy)
     * @param dampingRatio 1 for critical damping, below 1 bounces, above 1 is sluggish
     */
    public Spring(float stiffness, float dampingRatio, float initial) {
        if (!(stiffness > 0) || !(dampingRatio > 0)) {
            throw new IllegalArgumentException("stiffness and damping must be positive");
        }
        this.stiffness = stiffness;
        this.damping = 2 * dampingRatio * (float) Math.sqrt(stiffness);
        this.position = initial;
        this.target = initial;
    }

    public static Spring critical(float initial) {
        return new Spring(300, 1, initial);
    }

    public void setTarget(float value) {
        target = value;
    }

    /** Jumps to the value and stops. */
    public void snapTo(float value) {
        position = value;
        target = value;
        velocity = 0;
    }

    /** Advances by {@code seconds}, in small fixed sub-steps so the result does not depend on frame rate. */
    public void step(float seconds, boolean reducedMotion) {
        if (reducedMotion) {
            snapTo(target);
            return;
        }
        float left = seconds;
        while (left > 0) {
            float dt = Math.min(MAX_SUBSTEP, left);
            float accel = stiffness * (target - position) - damping * velocity;
            velocity += accel * dt;
            position += velocity * dt;
            left -= dt;
        }
        if (atRest()) {
            snapTo(target);
        }
    }

    public boolean atRest() {
        return Math.abs(target - position) < REST_DISTANCE && Math.abs(velocity) < REST_SPEED;
    }

    public float position() {
        return position;
    }

    public float velocity() {
        return velocity;
    }

    public float target() {
        return target;
    }
}
