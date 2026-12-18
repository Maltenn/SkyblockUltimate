package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class ProtectorSpots {
    record Spot(String label, int x, int z) {}
    record Sighting(Spot spot, int stage) {}

    static final Set<String> HEADS = Set.of("minecraft:player_head", "minecraft:player_wall_head");
    static final List<Spot> ALL = List.of(
            new Spot("South", -649, -219), new Spot("East", -644, -269),
            new Spot("Centre", -689, -273), new Spot("West", -727, -284),
            new Spot("North-east", -639, -328), new Spot("North", -678, -332));

    private ProtectorSpots() {}

    static Optional<Sighting> head(Vec3 p) {
        if (p.y() < 5 || p.y() > 9 || p.y() != Math.floor(p.y())) return Optional.empty();
        return ALL.stream().filter(s -> s.x == p.x() && s.z == p.z()).findFirst()
                .map(s -> new Sighting(s, (int) p.y() - 4));
    }

    static Optional<Spot> nearest(Vec3 p) {
        // The six 12-block circles do not overlap.
        return ALL.stream().filter(s -> range(s, p) <= 12).findFirst();
    }

    static long distance(Spot spot, Vec3 p) {
        return Math.round(range(spot, p));
    }

    private static double range(Spot spot, Vec3 p) {
        return Math.hypot(spot.x - p.x(), spot.z - p.z());
    }
}
