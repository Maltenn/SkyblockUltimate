package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.function.LongSupplier;

/** A decaying displacement from the live eye, so walking and turning remain immediate. */
public final class CameraGlide {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);
    private final LongSupplier nanos;
    private Vec3 initial = ZERO;
    private long start;
    private long duration;

    public CameraGlide(LongSupplier nanos) {
        this.nanos = nanos;
    }

    public boolean active() {
        return initial != ZERO;
    }

    public void cancel() {
        initial = ZERO;
    }

    /** Reject jitter, sideways and backward corrections. Allow rounding to a block centre. */
    public static boolean matches(Vec3 movement, Vec3 look, int range) {
        double length = movement.distanceTo(ZERO);
        double forward = movement.x() * look.x() + movement.y() * look.y() + movement.z() * look.z();
        return range > 0 && length >= 1 && length <= Math.min(65, range + 1.5) && forward >= length * 0.75;
    }

    public Vec3 jump(Vec3 movement, int millis) {
        long now = nanos.getAsLong();
        initial = sample(now).add(-movement.x(), -movement.y(), -movement.z());
        start = now;
        duration = Math.clamp(millis, 40, 200) * 1_000_000L;
        return initial;
    }

    public Vec3 offset() {
        return active() ? sample(nanos.getAsLong()) : ZERO;
    }

    private Vec3 sample(long now) {
        long elapsed = now - start;
        if (!active() || elapsed >= duration) {
            cancel();
            return ZERO;
        }
        if (elapsed <= 0) return initial;
        double remaining = 1 - (double) elapsed / duration;
        double scale = remaining * remaining;
        return new Vec3(initial.x() * scale, initial.y() * scale, initial.z() * scale);
    }
}
