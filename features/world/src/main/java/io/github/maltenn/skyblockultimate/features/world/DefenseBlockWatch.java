package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.HashMap;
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
    private final Map<Vec3, Integer> owners = new HashMap<>();

    /** The mob this block came from, seen on its way. Better than the nearest hurt one. */
    void owner(Vec3 corner, int id) {
        if (placed.containsKey(corner)) owners.put(corner, id);
    }

    boolean near(Vec3 corner, double range) {
        for (var p : placed.keySet()) if (p.distanceTo(corner) < range) return true;
        return false;
    }

    static boolean hurt(BodySeen body) {
        return body.type().equals("minecraft:player") && body.variant().equals("npc")
                && body.health().isPresent() && body.maxHealth().isPresent()
                && body.health().getAsDouble() < body.maxHealth().getAsDouble();
    }

    boolean change(BlockChanged event, Vec3 feet, long range) {
        Vec3 at = event.position();
        placed.remove(at);
        owners.remove(at);
        if (!"minecraft:air".equals(event.from()) || !IDS.contains(event.to())
                || feet == null || LivingMetalWatch.distance(at, feet) > range) return false;
        placed.put(at, event.atMillis());
        return true;
    }

    boolean empty() { return placed.isEmpty(); }

    List<Mark> marks(long now, Vec3 feet, long range, long limit, List<BodySeen> bodies) {
        placed.values().removeIf(t -> now - t >= DEFENSE_MAX_SECONDS * 1000L);
        owners.keySet().retainAll(placed.keySet());
        return placed.keySet().stream()
                .map(p -> new Mark(p, LivingMetalWatch.distance(p, feet), null))
                .filter(mark -> mark.distance <= range)
                .sorted(Comparator.comparingDouble(Mark::distance)).limit(limit)
                .map(m -> new Mark(m.corner, m.distance, owner(m.corner.add(.5, .5, .5), bodies, owners.get(m.corner)))).toList();
    }

    private static Owner owner(Vec3 center, List<BodySeen> bodies, Integer known) {
        double best = OWNER_RANGE;
        Owner owner = null;
        for (var body : bodies) {
            if (known != null ? body.id() != known : !hurt(body)) continue;
            Vec3 point = body.box().center();
            double distance = point.distanceTo(center);
            if (known != null || distance <= best) {
                best = distance;
                owner = new Owner(body.id(), point);
            }
        }
        return owner;
    }
}
