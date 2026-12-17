package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class IceScanTest {
    private final List<BlockSeen> blocks = new ArrayList<>();

    private void patch(int x, int y, int width, int depth) {
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) {
                blocks.add(new BlockSeen(i == 0 && j == 1 ? IceScan.PACKED : IceScan.ICE,
                        new Vec3(x + i, y, j - depth / 2), BlockSeen.Holder.PLACED, OptionalInt.empty()));
            }
        }
    }

    @Test
    void alignedFloorsAndFallback() {
        patch(12, 60, 3, 3);
        patch(5, 61, 5, 5);
        patch(-4, 62, 7, 7);
        patch(-20, 61, 4, 3);
        patch(0, 60, 1, 1);
        var scan = new IceScan(new Vec3(12, 61, 0));
        var boards = scan.read(blocks, p -> Optional.of(p.x() == 13 && p.z() == 0
                ? "minecraft:stone" : "minecraft:air"), true);
        assertEquals(List.of(3, 5, 7), boards.stream().map(IceBoard::n).toList());
        for (var b : boards) {
            assertEquals(new Cell(b.n() - 1, b.n() / 2), b.entry());
            assertEquals(new Cell(0, b.n() / 2), b.exit());
            assertTrue(b.obstaclesRead());
            assertEquals(Tile.WALKED, b.tile(new Cell(0, 1)));
        }
        assertEquals(Tile.BLOCKED, boards.getFirst().tile(new Cell(1, 1)));
        var unknown = scan.read(blocks, p -> fail(), false).getFirst();
        assertFalse(unknown.obstaclesRead());
        assertEquals(Tile.FREE, unknown.tile(new Cell(1, 1)));
    }

    @Test
    void singleFromNearEdgeAndMissingFloor() {
        patch(-3, 60, 3, 3);
        blocks.removeFirst();
        var scan = new IceScan(new Vec3(-1.5, 61, 2));
        var board = scan.read(blocks, p -> Optional.empty(), true).getFirst();
        assertEquals(new Cell(1, 2), board.entry());
        assertEquals(Tile.BLOCKED, board.tile(new Cell(0, 0)));
        assertFalse(board.obstaclesRead());
        assertEquals(board.entry(), board.cellAt(board.centre(board.entry())).orElseThrow());
        assertTrue(board.cellAt(board.centre(board.entry()).add(0, .5, 0)).isEmpty());
    }
}
