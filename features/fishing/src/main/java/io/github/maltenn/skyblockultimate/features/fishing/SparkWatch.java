package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class SparkWatch {
    record Spark(int id, Vec3 position, double distance, long ageSeconds) {}
    record Snapshot(List<Spark> live, int appeared, int collected, int missed) {}
    private record Seen(long firstMillis, double distance) {}

    private static final Snapshot EMPTY = new Snapshot(List.of(), 0, 0, 0);
    private Map<Integer, Seen> previous = Map.of();

    Snapshot update(List<HeadStand> held, List<HeadStand> worn, Optional<Vec3> player,
            Set<String> textures, long nowMillis, double pickupRange) {
        if (previous.isEmpty() && held.isEmpty() && worn.isEmpty()) return EMPTY;
        var current = new HashMap<Integer, Seen>();
        var live = new ArrayList<Spark>();
        for (var slot : List.of(held, worn)) {
            for (var head : slot) {
                int id = head.id();
                if (!textures.contains(head.texture()) || current.containsKey(id)) continue;
                var old = previous.get(id);
                long first = old == null ? nowMillis : old.firstMillis();
                double distance = player.map(head.position()::distanceTo).orElse(Double.POSITIVE_INFINITY);
                current.put(id, new Seen(first, distance));
                long age = head.ageTicks().isPresent() ? head.ageTicks().getAsLong() / 20
                        : Math.max(0, nowMillis - first) / 1000;
                live.add(new Spark(id, head.position(), distance, age));
            }
        }
        int collected = 0;
        int missed = 0;
        for (var entry : previous.entrySet()) {
            if (current.containsKey(entry.getKey())) continue;
            if (entry.getValue().distance() <= pickupRange) collected++;
            else missed++;
        }
        int appeared = previous.isEmpty() ? live.size() : 0;
        previous = current;
        live.sort(Comparator.comparingDouble(Spark::distance));
        return new Snapshot(List.copyOf(live), appeared, collected, missed);
    }

    void clear() {
        previous = Map.of();
    }
}
