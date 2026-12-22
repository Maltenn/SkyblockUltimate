package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;

/** Source: SBO ArrowGuessBurrow.kt HUB_BOUNDS (Apache-2.0, measured Dec 2026); game geometry. */
final class HubBounds {
    private HubBounds() {}

    static boolean contains(Fit b) {
        return b.x() > -282 && b.x() <= 204 && b.y() > 70 && b.y() <= 101 && b.z() > -207 && b.z() <= 193;
    }

    static double exit(Vec3 o, Vec3 d) {
        return Math.min(exit(o.x(), d.x(), -282, 204), Math.min(exit(o.y(), d.y(), 70, 101),
                exit(o.z(), d.z(), -207, 193)));
    }

    private static double exit(double origin, double velocity, int min, int max) {
        return velocity == 0 ? Double.POSITIVE_INFINITY : ((velocity > 0 ? max : min) - origin) / velocity;
    }
}
