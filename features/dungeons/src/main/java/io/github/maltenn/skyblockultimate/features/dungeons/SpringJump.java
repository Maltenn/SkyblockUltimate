package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

final class SpringJump {
    private final double start;
    private final long deadline;
    private double peak;
    private boolean done;

    SpringJump(Optional<Vec3> feet, long now) {
        done = feet.isEmpty();
        start = peak = feet.map(Vec3::y).orElse(0.0);
        deadline = now + 3000;
    }

    boolean done() { return done; }

    void sample(Optional<Vec3> feet, long now) {
        if (done) return;
        if (feet.isEmpty()) {
            peak = start;
            done = true;
            return;
        }
        double y = feet.get().y();
        if (now <= deadline) peak = Math.max(y, peak);
        done = now >= deadline || y <= peak - 1;
    }

    long tenths() {
        return done && peak - start >= 1 ? Math.round((peak - start) * 10) : 0;
    }
}
