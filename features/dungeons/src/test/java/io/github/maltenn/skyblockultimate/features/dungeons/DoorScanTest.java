package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import java.util.ArrayList;
import java.util.OptionalInt;

class DoorScanTest {
    private final List<BlockSeen> blocks = new ArrayList<>();

    private void wall(String id, int x, int y, int z, int width, int height, int depth) {
        for (int i = x; i < x + width; i++) {
            for (int j = y; j < y + height; j++) {
                for (int k = z; k < z + depth; k++) {
                    blocks.add(new BlockSeen(id, new Vec3(i, j, k), BlockSeen.Holder.PLACED, OptionalInt.empty()));
                }
            }
        }
    }

    @Test
    void separateWallsAcrossZero() {
        wall(DoorScan.COAL, -1, -2, -4, 3, 4, 1);
        wall(DoorScan.RED, -1, -2, 4, 3, 4, 1);
        assertEquals(List.of(new Door(WITHER, new Box(new Vec3(-1, -2, -4), new Vec3(2, 2, -3))),
                new Door(BLOOD, new Box(new Vec3(-1, -2, 4), new Vec3(2, 2, 5)))), DoorScan.find(blocks));
    }

    @Test
    void rotatedAndDoubleThick() {
        wall(DoorScan.COAL, 0, 64, 0, 2, 4, 3);
        wall(DoorScan.COAL, 5, 64, 0, 1, 4, 3);
        assertEquals(2, DoorScan.find(blocks).size());
    }

    @Test
    void rejectsFloorDecorationLineAndSparseL() {
        wall(DoorScan.COAL, 0, 0, 0, 10, 1, 10);
        wall(DoorScan.COAL, 0, 5, 0, 1, 1, 1);
        wall(DoorScan.COAL, 0, 8, 0, 3, 1, 1);
        wall(DoorScan.COAL, 0, 11, 0, 3, 1, 1);
        wall(DoorScan.COAL, 0, 12, 0, 1, 3, 1);
        assertTrue(DoorScan.find(blocks).isEmpty());
    }

    @Test
    void ignoresEquipmentAndNeverCombinesMaterials() {
        wall(DoorScan.COAL, 0, 0, 0, 2, 4, 1);
        wall(DoorScan.RED, 2, 0, 0, 1, 4, 1);
        wall("minecraft:stone", 3, 0, 0, 3, 4, 1);
        assertTrue(DoorScan.find(blocks).isEmpty());
        wall(DoorScan.COAL, 2, 0, 0, 1, 4, 1);
        for (var holder : List.of(BlockSeen.Holder.WORN, BlockSeen.Holder.CARRIED)) {
            assertTrue(DoorScan.find(blocks.stream().map(b ->
                    new BlockSeen(b.block(), b.position(), holder, OptionalInt.of(4))).toList()).isEmpty());
        }
    }
}
