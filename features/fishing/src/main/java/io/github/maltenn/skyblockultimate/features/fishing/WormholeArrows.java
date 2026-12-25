package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.FloatingArrow;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;

/**
 * Where the arrows of worn Froggles lead. They only show a direction, so the place is the known wormhole that lies that
 * way. Idea: SkyHanni WormholeFinder.kt.
 */
final class WormholeArrows {
    /** Within about 11 degrees. */
    private static final double AIM = .98;
    /** Closer than this the arrow swings around and the ring itself is in view. */
    private static final double NEAR = 8;
    private static final long KEEP_MILLIS = 5_000;
    private Vec3 target;
    private long seen;

    /** The nearest place an arrow points at, or null. Kept for five seconds so a flicker does not end the way. */
    Vec3 update(List<FloatingArrow> arrows, Vec3 player, List<Vec3> places, long now) {
        Vec3 next = null;
        for (var arrow : arrows) {
            Vec3 match = match(arrow, player, places);
            if (match != null && (next == null || player.distanceTo(match) < player.distanceTo(next))) next = match;
        }
        if (next != null) {
            target = next;
            seen = now;
        } else if (now - seen > KEEP_MILLIS) {
            target = null;
        }
        if (target != null && level(player, target) <= NEAR) target = null;
        return target;
    }

    private static Vec3 match(FloatingArrow arrow, Vec3 player, List<Vec3> places) {
        Vec3 best = null;
        double aim = AIM;
        for (Vec3 place : places) {
            double away = level(player, place);
            if (away <= NEAR) continue;
            double score = (arrow.direction().x() * (place.x() - player.x())
                    + arrow.direction().z() * (place.z() - player.z())) / away;
            if (score < aim) continue;
            aim = score;
            best = place;
        }
        return best;
    }

    private static double level(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
}
