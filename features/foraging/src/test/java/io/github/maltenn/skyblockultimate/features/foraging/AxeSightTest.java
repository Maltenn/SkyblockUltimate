package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AxeSightTest implements VisibleBlocks {
    static final String FIG = "minecraft:stripped_spruce_log";
    final Map<Vec3, String> visible = new HashMap<>();
    int reads;

    public boolean available() { return true; }
    public Optional<BlockCube> cube(Vec3 center, int low, int high) {
        reads++;
        assertEquals(4, low);
        assertEquals(4, high);
        return Optional.of(new BlockCube(center, visible.entrySet().stream().filter(e -> {
            var p = e.getKey();
            return Math.abs(p.x() - center.x()) <= 4 && Math.abs(p.y() - center.y()) <= 4
                    && Math.abs(p.z() - center.z()) <= 4;
        }).map(e -> new TargetBlock(e.getValue(), e.getKey())).toList()));
    }

    @Test void obstaclesAndBudget() {
        var path = AxeFlight.trace(new Vec3(.5, .5, .5), new Vec3(0, 0, 1), 50).blocks();
        var sight = new AxeSight(this);
        assertTrue(sight.find("galatea", List.of(), 8).isEmpty());
        assertEquals(0, reads);
        assertTrue(sight.find("galatea", path, 8).isEmpty());
        assertEquals(AxeSight.MAX_CUBES, reads);
        visible.put(path.get(10), FIG);
        for (String id : List.of("stone", "oak_log", "oak_leaves")) {
            visible.put(path.get(4), "minecraft:" + id);
            assertEquals(id.endsWith("leaves"), sight.find("foraging_2", path, 8).isPresent());
        }
    }

    @Test void layers() {
        Vec3 hit = new Vec3(0, 0, 0);
        var logs = List.of(hit, hit.add(0, -1, 0), hit.add(0, 1, 0), hit.add(2, 0, 0), hit.add(4, 0, 0));
        logs.forEach(p -> visible.put(p, "minecraft:stripped_birch_log"));
        visible.put(hit.add(1, 0, 0), "minecraft:stripped_mangrove_log");
        for (int cap : List.of(3, 5)) assertEquals(logs.subList(0, cap),
                new AxeSight(this).find("foraging_3", List.of(hit), cap).orElseThrow().logs());
    }
}
