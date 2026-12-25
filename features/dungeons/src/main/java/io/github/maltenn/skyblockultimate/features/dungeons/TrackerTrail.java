package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/** The particles of one use of the Secret Tracker: a straight, even trail from the player towards the secret. */
final class TrackerTrail {
    private static final int LEAST = 4, MOST = 80;
    private final List<Vec3> points = new ArrayList<>();
    private final Vec3 eye;
    private double far = -1;
    private long last;

    TrackerTrail(Vec3 eye) { this.eye = eye; }

    boolean flying(long now) { return !points.isEmpty() && now - last < 200; }

    void far(double blocks) { far = blocks; }

    /** Bone meal and other green sparks do not continue the trail. */
    boolean accept(ParticleSent packet) {
        // The speed is NaN where the platform cannot read it.
        if (packet.count() != 1 || packet.speed() > 0 || points.size() >= MOST) return false;
        Vec3 p = packet.position();
        if (points.isEmpty() ? p.distanceTo(eye) > 4 : p.distanceTo(points.getLast()) > 1 || p.equals(points.getLast())) return false;
        points.add(p);
        last = packet.atMillis();
        return true;
    }

    /** Null until both the direction and the distance are known. */
    Vec3 end() {
        int n = points.size();
        if (far < 0 || n < LEAST) return null;
        // Least squares over the order of the points: server rounding cancels out.
        double middle = (n - 1) / 2.0, spread = 0, x = 0, y = 0, z = 0, mx = 0, my = 0, mz = 0;
        for (int i = 0; i < n; i++) {
            Vec3 p = points.get(i);
            double d = i - middle;
            spread += d * d;
            x += d * p.x();
            y += d * p.y();
            z += d * p.z();
            mx += p.x() / n;
            my += p.y() / n;
            mz += p.z() / n;
        }
        x /= spread;
        y /= spread;
        z /= spread;
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < .05) return null;
        return new Vec3(mx, my, mz).add(-x * middle, -y * middle, -z * middle)
                .add(x / length * far, y / length * far, z / length * far);
    }
}
