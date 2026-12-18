package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;

/** No ground flag in PlayerPosition. Require three level samples to reject the apex of a jump. */
final class LandingDetector {
    private double y;
    private int stable;
    private Vec3 previous;
    private MirrorPoint last;

    void reset() {
        stable = 0;
        previous = null;
        last = null;
    }

    Optional<MirrorPoint> sample(Vec3 feet, long millis) {
        stable = Math.abs(y - feet.y()) < .001 ? Math.min(3, stable + 1) : 1;
        y = feet.y();
        if (stable < 3 || previous != null
                && Math.hypot(feet.x() - previous.x(), feet.z() - previous.z()) < .8) return Optional.empty();
        MirrorPoint point = MirrorPoint.under(feet);
        if (point.equals(last)) return Optional.empty();
        last = point;
        previous = feet;
        return Optional.of(point);
    }
}
