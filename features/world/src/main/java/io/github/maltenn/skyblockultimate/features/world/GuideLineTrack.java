package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;

/** One approach. Keep the last three seconds in primitive storage, including both endpoints. */
final class GuideLineTrack {
    final Target target;
    final long started;
    private final long[] times = new long[16];
    private final double[] distances = new double[times.length];
    private int first;
    private int size;
    private boolean armed = true;
    private double speed;

    GuideLineTrack(Target target, long now) {
        this.target = target;
        started = now;
    }

    double distance(Vec3 feet) {
        double dx = target.x() + .5 - feet.x();
        double dz = target.z() + .5 - feet.z();
        double dy = target.y().isPresent() ? target.y().getAsInt() + .5 - feet.y() : 0;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    boolean reached(double distance, long radius) {
        if (distance > radius + 2) armed = true;
        if (!armed || distance > radius) return false;
        armed = false;
        return true;
    }

    void resetSpeed() {
        size = 0;
        speed = 0;
    }

    void sample(double distance, long now) {
        int previous = (first + size + times.length - 1) % times.length;
        if (size > 0 && (now <= times[previous] || Math.abs(distance - distances[previous]) > 30)) {
            resetSpeed();
        }
        while (size > 0 && (size == times.length || now - times[first] > 3000)) {
            first = (first + 1) % times.length;
            size--;
        }
        int next = (first + size++) % times.length;
        times[next] = now;
        distances[next] = distance;
        speed = size == 1 ? 0 : (distances[first] - distance) * 1000 / (now - times[first]);
    }

    /** Negative means there is no useful estimate. */
    long eta(double distance) {
        return speed >= 1 ? Math.round(distance / speed) : -1;
    }
}
