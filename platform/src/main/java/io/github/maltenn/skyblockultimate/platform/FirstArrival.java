package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition.Arrival;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.lang.ref.WeakReference;
import java.util.Optional;

/** Client-thread packet snapshot. Neither a replaced connection nor its world is kept alive. */
final class FirstArrival {
    private WeakReference<Object> connection = new WeakReference<>(null);
    private WeakReference<Object> level = new WeakReference<>(null);
    private Arrival arrival;

    private boolean current(Object listener, Object world) {
        return listener != null && world != null && connection.refersTo(listener) && level.refersTo(world);
    }

    Optional<Arrival> read(Object listener, Object world) {
        return current(listener, world) ? Optional.ofNullable(arrival) : Optional.empty();
    }

    void observe(Object listener, Object world, boolean absolute, double x, double y, double z,
            float yaw, float pitch) {
        if (listener == null || world == null) return;
        if (!current(listener, world)) {
            connection = new WeakReference<>(listener);
            level = new WeakReference<>(world);
            arrival = null;
        }
        if (absolute && arrival == null) arrival = new Arrival(new Vec3(x, y, z), new Look(yaw, pitch));
    }
}
