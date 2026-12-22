package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MushroomWatchTest {
    private final MushroomWatch watch = new MushroomWatch();
    private final Vec3 feet = new Vec3(0, 0, 0);
    private String id = "minecraft:brown_mushroom";
    private int probes;
    private final VisibleBlocks blocks = new VisibleBlocks() {
        public Optional<BlockCube> cube(Vec3 p, int low, int high) {
            probes++;
            return id == null ? Optional.empty() : Optional.of(new BlockCube(p, List.of(new TargetBlock(id, p))));
        }
    };

    private Map<Vec3, Boolean> scan(long now) {
        Map<Vec3, Boolean> seen = new LinkedHashMap<>();
        watch.scan(now, feet, 32, blocks, seen::put);
        return seen;
    }

    @Test
    void edgesAndNegativeFloors() {
        watch.packet(new Vec3(-1.55, .9, -.45), feet, 8, 0);
        watch.packet(new Vec3(.55, .2, .45), feet, 8, 0);
        watch.packet(new Vec3(1.4499, .1, .5), feet, 8, 0);
        watch.packet(new Vec3(.5, .1, 1.551), feet, 8, 0);
        watch.packet(new Vec3(8.5, .1, .5), feet, 8, 0);
        assertEquals(Set.of(new Vec3(-2, 0, -1), feet), scan(0).keySet());
    }

    @Test
    void onlyPacketsRenewAndOnlyFirstSightFires() {
        var p = new Vec3(.5, .1, .5);
        watch.packet(p, feet, 8, 0);
        id = null;
        assertTrue(scan(500).isEmpty());
        id = "minecraft:stone";
        assertTrue(scan(800).isEmpty());
        id = "minecraft:red_mushroom";
        assertEquals(Map.of(feet, true), scan(900));
        watch.packet(p, feet, 8, 1000);
        id = null;
        assertTrue(scan(2000).isEmpty());
        id = "minecraft:brown_mushroom";
        assertEquals(Map.of(feet, false), scan(3999));
        assertTrue(scan(4000).isEmpty());
        watch.packet(p, feet, 8, 4100);
        assertEquals(Map.of(feet, true), scan(4100));
        watch.remove(feet);
        assertTrue(scan(4101).isEmpty());
    }

    @Test
    void evictsOldestAndProbesNearest24() {
        for (int i = 0; i < 65; i++) watch.packet(new Vec3(i % 9 + .5, 0, i / 9 + .5), feet, 32, i);
        var result = scan(100);
        assertEquals(24, probes);
        assertEquals(24, result.size());
        assertFalse(result.containsKey(feet));
        assertTrue(result.containsKey(new Vec3(1, 0, 0)));
        assertFalse(result.containsKey(new Vec3(8, 0, 6)));
    }
}
