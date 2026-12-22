package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class DefenseBlockWatch {
    static final int DEFENSE_MAX_SECONDS = 60, OWNER_RANGE = 15;
    static final Set<String> IDS = Stream.concat(Stream.of("minecraft:diamond_block"),
            Stream.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                    "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")
                    .map(color -> "minecraft:" + color + "_stained_glass")).collect(Collectors.toUnmodifiableSet());

    record Owner(int id, Vec3 center) {}
    record Mark(Vec3 corner, double distance, Owner owner) {}

    private final Map<Vec3, Long> placed = new LinkedHashMap<>();

    boolean change(BlockChanged event, Vec3 feet, long range) {
        Vec3 at = event.position();
        placed.remove(at);
        if (!"minecraft:air".equals(event.from()) || !IDS.contains(event.to())
                || feet == null || LivingMetalWatch.distance(at, feet) > range) return false;
        placed.put(at, event.atMillis());
        return true;
    }

    boolean empty() { return placed.isEmpty(); }

    List<Mark> marks(long now, Vec3 feet, long range, long limit, List<BodySeen> bodies) {
        placed.values().removeIf(t -> now - t >= DEFENSE_MAX_SECONDS * 1000L);
        return placed.keySet().stream()
                .map(p -> new Mark(p, LivingMetalWatch.distance(p, feet), null))
                .filter(mark -> mark.distance <= range)
                .sorted(Comparator.comparingDouble(Mark::distance)).limit(limit)
                .map(m -> new Mark(m.corner, m.distance, owner(m.corner.add(.5, .5, .5), bodies))).toList();
    }

    private static Owner owner(Vec3 center, List<BodySeen> bodies) {
        double best = OWNER_RANGE;
        Owner owner = null;
        for (var body : bodies) {
            if (!body.type().equals("minecraft:player") || !body.variant().equals("npc")
                    || body.health().isEmpty() || body.maxHealth().isEmpty()
                    || body.health().getAsDouble() >= body.maxHealth().getAsDouble()) continue;
            Vec3 point = body.box().center();
            double distance = point.distanceTo(center);
            if (distance <= best) {
                best = distance;
                owner = new Owner(body.id(), point);
            }
        }
        return owner;
    }
}
