package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class DangerFloorTest {
    private static final String RED = "minecraft:red_terracotta";
    private final DangerFloor floor = new DangerFloor();
    private final Vec3 feet = new Vec3(0, 64, 0);
    private final Vec3 below = feet.add(-1, -1, -1);

    @Test
    void ladderAndRemoval() {
        String from = "stone";
        int level = 0;
        for (String color : List.of("green", "lime", "yellow", "orange", "pink", "red")) {
            String to = "minecraft:" + color + "_terracotta";
            floor.change(from, to, below, 0);
            assertEquals(++level, floor.under(feet));
            from = to;
        }
        floor.change(from, "unknown", below, 1);
        floor.change("unknown", "other", below, 2);
        assertEquals(0, floor.under(feet));
        assertTrue(floor.near(feet, 4).isEmpty());
    }

    @Test
    void footprintIncludesEdgesAndDepthsOneThroughFive() {
        for (int depth = -1; depth <= 6; depth++) {
            floor.clear();
            floor.change("", RED, feet.add(-1, -depth, -1), 0);
            assertEquals(depth >= 1 && depth <= 5 ? 6 : 0, floor.under(feet.add(.29, .8, .29)));
            assertEquals(0, floor.under(feet.add(1, 0, 0)));
        }
        floor.change("", "minecraft:lime_terracotta", below, 0);
        floor.change("", RED, feet.add(0, -5, 0), 0);
        assertEquals(6, floor.under(feet));
    }

    @Test
    void nearestFirstWithHorizontalAndVerticalLimits() {
        for (int x = 10; x >= -10; x--) {
            for (int z = -10; z <= 10; z++) floor.change("", RED, feet.add(x, -1, z), 0);
        }
        floor.change("", RED, feet.add(0, 7, 0), 0);
        floor.change("", RED, feet.add(0, -6, 0), 0);
        assertEquals(6, floor.near(feet, 1).size());
        var near = floor.near(feet, 8);
        assertEquals(64, near.size());
        var radii = near.stream().map(t -> Math.hypot(t.position().x(), t.position().z())).toList();
        assertEquals(radii.stream().sorted().toList(), radii);
    }

    @Test
    void scanReplacesOnlyItsCubeAndOnlyUsesPlacedDangerTiles() {
        floor.change("", RED, below, 0);
        floor.change("", RED, feet.add(13, 0, 0), 0);
        floor.seed(List.of(new BlockSeen(RED, below, BlockSeen.Holder.WORN, OptionalInt.of(2)),
                new BlockSeen("minecraft:chest", feet, BlockSeen.Holder.PLACED, OptionalInt.empty())), feet, 1);
        assertEquals(0, floor.under(feet));
        assertEquals(1, floor.near(feet, 15).size());
    }

    @Test
    void ageDistanceAndOldestEviction() {
        floor.change("", RED, below, 0);
        floor.change("", RED, feet.add(49, 0, 0), 1);
        floor.prune(feet, 60_000);
        assertEquals(1, floor.near(feet, 50).size());
        floor.prune(feet, 60_001);
        assertTrue(floor.near(feet, 50).isEmpty());
        for (int i = 0; i <= 4096; i++) floor.change("", RED, below.add(i, 0, 0), i);
        assertEquals(0, floor.under(feet.add(-.5, 0, -.5)));
        assertEquals(6, floor.under(feet.add(.5, 0, -.5)));
    }
}
