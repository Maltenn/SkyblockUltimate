package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.Cell;
import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** A real board (Skyblocker, LGPL-3.0) in every rotation, with and without the frame of the room. */
class SilverfishRoomTest {
    @Test
    void realBoardInEveryRotation() throws IOException {
        var rows = RealRooms.table("ice_path");
        assertEquals(17, rows.size());
        for (var frame : RealRooms.frames()) {
            var ice = new ArrayList<BlockSeen>();
            var above = new HashSet<Vec3>();
            for (int row = 0; row < 17; row++) {
                for (int col = 0; col < 17; col++) {
                    var p = RealRooms.at(frame, 23 - col, 66, 24 - row);
                    ice.add(new BlockSeen("minecraft:ice", p, BlockSeen.Holder.PLACED, OptionalInt.empty()));
                    if (rows.get(row)[0].charAt(col) == 'o') above.add(p);
                }
            }
            Function<Vec3, Optional<String>> top =
                    p -> Optional.of(above.contains(p) ? "minecraft:cobblestone" : "minecraft:air");
            var start = RealRooms.at(frame, 23 - 15, 67, 24 - 15).add(.5, 0, .5);
            var fish = new BodySeen(1, SilverfishScan.SILVERFISH, "", start, Box.around(start, .4, .3));
            var door = RealRooms.at(frame, 15, 67, 3).add(.5, 0, .5);
            var snapshot = SilverfishScan.snapshot(ice, top, true, List.of(fish), door);
            var exits = Set.of(cell(frame, 14), cell(frame, 15), cell(frame, 16));
            for (var read : List.of(SilverfishScan.read(snapshot, frame), SilverfishScan.read(snapshot, door))) {
                assertEquals("ready", read.status());
                var board = read.board().orElseThrow();
                assertEquals(exits, board.exits());
                var plan = SilverfishSolver.solve(board, read.fish());
                assertEquals(SilverfishSolver.Status.PLAN, plan.status());
                // Skyblocker's own test expects ten slides here.
                assertEquals(10, plan.pushes().size());
                assertTrue(exits.contains(plan.pushes().getLast().to()));
            }
            assertTrue(SilverfishScan.read(snapshot, frame).board().orElseThrow().certain());
        }
    }

    private static Cell cell(RoomFrame frame, int x) {
        return SilverfishBoard.cellAt(RealRooms.at(frame, x, 0, 24));
    }
}
