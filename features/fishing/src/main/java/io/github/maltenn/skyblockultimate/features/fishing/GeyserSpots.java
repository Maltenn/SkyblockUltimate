package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophySpotSignals.*;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

final class GeyserSpots {
    private record Source(Vec3 center, long last, boolean confirmed) {}
    private final List<Source> sources = new ArrayList<>(4);

    void accept(ParticleSent packet) {
        if (!geyser(packet)) return;
        long now = packet.atMillis();
        expire(now);
        Vec3 point = packet.position();
        int closest = -1;
        double limit = 1.5;
        for (int i = 0; i < sources.size(); i++) {
            double distance = sideways(sources.get(i).center, point);
            if (distance <= limit) {
                limit = distance;
                closest = i;
            }
        }
        if (closest >= 0) {
            sources.set(closest, new Source(sources.get(closest).center, now, true));
        } else if (sources.size() < 4) {
            sources.add(new Source(new Vec3(point.x(), LAVA - .05, point.z()), now, false));
        }
    }

    List<Vec3> visible(Vec3 feet, long now) {
        expire(now);
        if (sources.isEmpty()) return List.of();
        List<Vec3> result = new ArrayList<>(4);
        for (var source : sources)
            if (source.confirmed && feet.distanceTo(source.center) <= 64) result.add(source.center);
        return result;
    }

    private void expire(long now) {
        sources.removeIf(s -> now - s.last >= 10_000);
    }

    static boolean inside(Vec3 center, Vec3 bobber, boolean lava) {
        return lava && bobber != null && Math.abs(bobber.y() - LAVA) <= 3 && sideways(center, bobber) <= RADIUS;
    }

    private static double sideways(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
}
