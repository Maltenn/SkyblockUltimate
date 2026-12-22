package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class AxeSight {
    static final int MAX_CUBES = 8;
    record Hit(String kind, List<Vec3> logs) {
        Vec3 position() { return logs.getFirst(); }
    }

    private final VisibleBlocks world;

    AxeSight(VisibleBlocks world) { this.world = world; }

    Optional<Hit> find(String island, List<Vec3> path, int limit) {
        Map<Vec3, String> seen = new HashMap<>();
        Vec3 center = null;
        int reads = 0;
        for (Vec3 p : path) {
            if (center == null || span(center, p) > 4) {
                if (reads == MAX_CUBES || !read(p, seen)) break;
                reads++;
                center = p;
            }
            String block = seen.get(p);
            if (block == null || AxeTrees.passable(block)) continue;
            var kind = AxeTrees.kind(island, block);
            if (kind.isEmpty()) break;
            if (reads < MAX_CUBES && span(center, p) > 1) read(p, seen);
            seen.values().removeIf(id -> !AxeTrees.sameCut(block, id));
            return Optional.of(new Hit(kind.get(), cluster(p, seen.keySet(), limit)));
        }
        return Optional.empty();
    }

    private boolean read(Vec3 p, Map<Vec3, String> seen) {
        var cube = world.cube(p, 4, 4);
        cube.ifPresent(c -> c.visible().forEach(b -> seen.put(b.position(), b.block())));
        return cube.isPresent();
    }

    private static double span(Vec3 a, Vec3 b) {
        return Math.max(Math.abs(a.x() - b.x()), Math.max(Math.abs(a.y() - b.y()), Math.abs(a.z() - b.z())));
    }

    private static List<Vec3> cluster(Vec3 hit, Set<Vec3> remaining, int limit) {
        var order = Comparator.comparingDouble(hit::distanceTo).thenComparingDouble(Vec3::y)
                .thenComparingDouble(Vec3::x).thenComparingDouble(Vec3::z);
        List<Vec3> result = new ArrayList<>(), layer = List.of(hit);
        remaining.remove(hit);
        while (!layer.isEmpty()) {
            var next = new ArrayList<Vec3>();
            for (var p : layer) {
                result.add(p);
                if (result.size() == limit) return List.copyOf(result);
                remaining.removeIf(q -> {
                    if (span(p, q) > 2) return false;
                    next.add(q);
                    return true;
                });
            }
            next.sort(order);
            layer = next;
        }
        return List.copyOf(result);
    }
}
