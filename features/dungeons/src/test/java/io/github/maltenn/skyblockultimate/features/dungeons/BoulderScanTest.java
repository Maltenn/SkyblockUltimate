package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class BoulderScanTest {
    static BoulderBoard walls() {
        return BoulderBoard.parse("......." + "......#" + "######." + "......." + "#......" + ".######" + ".......");
    }

    static BlockSeen block(String id, Vec3 p) {
        return new BlockSeen("minecraft:" + id, p, BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    static List<BlockSeen> blocks(BoulderBoard board, boolean chest) {
        var result = new ArrayList<BlockSeen>();
        for (int i = 0; i < 49; i++) {
            if (!board.has(i / 7, i % 7)) continue;
            Vec3 p = board.cellCentre(i / 7, i % 7);
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    for (int y = 0; y < 3; y++) {
                        result.add(block(i % 2 == 0 ? "birch_planks" : "jungle_planks",
                                p.add(x - 1.5, y - 1.5, z - 1.5)));
                    }
                }
            }
        }
        if (chest) result.add(block("chest", board.cellCentre(-1, 3).add(-.5, -1.5, -.5)));
        return result;
    }

    @Test
    void rotationsPhasesAndStrays() {
        for (int n : new int[]{-7, 12}) {
            for (var axis : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
                var b = new BoulderBoard(walls().boxes() | 1L << 17 | 1L << 15, n, n + 2, axis[0], axis[1], 63, true);
                var rows = blocks(b, true);
                rows.add(block("birch_planks", new Vec3(n + 23, 63, n)));
                rows.add(block("birch_planks", new Vec3(n + 24, 63, n)));
                rows.add(block("jungle_planks", new Vec3(n - 24, 63, n)));
                var read = BoulderScan.read(rows, b.cellCentre(7, 3), BoulderScan.Memory.EMPTY);
                assertEquals(b, read.board().orElseThrow());
            }
        }
    }

    @Test
    void playerOrientsShortHullTentatively() {
        var b = walls().with(1L << 3 | 1L << 45);
        var result = BoulderScan.read(blocks(b, false), b.cellCentre(7, 3), BoulderScan.Memory.EMPTY);
        var board = result.board().orElseThrow();
        assertFalse(board.exact());
        assertEquals(b.boxes(), board.boxes());
    }

    @Test
    void cubeAloneNeedsTwoReadsAndPreservesDistantCells() {
        var b = walls();
        var entrance = blocks(b, false).stream().filter(p -> p.position().z() >= 10).toList();
        var first = BoulderScan.read(entrance, b.cellCentre(7, 3), BoulderScan.Memory.EMPTY);
        assertEquals("reading", first.status());
        assertTrue(first.board().isEmpty());
        var far = blocks(b, true).stream().filter(p -> p.position().z() <= 12).toList();
        var second = BoulderScan.read(far, new Vec3(10, 1, 0), first.memory());
        assertEquals(b, second.board().orElseThrow());
        var third = BoulderScan.read(entrance, b.cellCentre(7, 3), second.memory());
        assertEquals(b, third.board().orElseThrow());
    }
}
