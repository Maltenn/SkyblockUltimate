package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Cell;
import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** The fifteen squares Odin (BSD-3) knows, on their real place, in every rotation. */
class IceRoomTest {
    private static final int[][] SQUARES = {{14, 7, 3, 69}, {13, 12, 5, 70}, {12, 19, 7, 71}};

    @Test
    void everySquareGetsAFullWayWithFewTurns() throws IOException {
        var rows = RealRooms.table("ice_fill");
        assertEquals(15, rows.size());
        int ours = 0, odin = 0;
        for (var frame : RealRooms.frames()) {
            for (var row : rows) {
                String[] cells = row[0].split("/");
                int n = cells.length;
                var ice = new ArrayList<BlockSeen>();
                var above = new HashSet<Vec3>();
                for (int[] square : SQUARES) {
                    for (int i = 0; i < square[2] * square[2]; i++) {
                        int x = square[0] + i % square[2], z = square[1] + i / square[2];
                        ice.add(block(RealRooms.at(frame, x, square[3], z)));
                        if (square[2] == n && cells[i / n].charAt(i % n) == 'o') {
                            above.add(RealRooms.at(frame, x, square[3], z));
                        }
                    }
                }
                // Ice beside a square, as a stair or a path in the room would be.
                ice.add(block(RealRooms.at(frame, 15, 69, 10)));
                ice.add(block(RealRooms.at(frame, 15, 71, 18)));
                Function<Vec3, Optional<String>> top =
                        p -> Optional.of(above.contains(p) ? "minecraft:cobblestone" : "minecraft:air");
                var boards = IceScan.read(ice, top, true, frame);
                assertEquals(List.of(3, 5, 7), boards.stream().map(IceBoard::n).toList());
                var board = boards.get(n / 2 - 1);
                int[] square = SQUARES[n / 2 - 1];
                assertEquals(RealRooms.at(frame, 15, square[3], square[1]).add(.5, 1.02, .5), board.centre(board.entry()));
                assertEquals(RealRooms.at(frame, 15, square[3], square[1] + n - 1).add(.5, 1.02, .5),
                        board.centre(board.exit()));
                var result = IceRoute.solve(board, board.entry(), Set.of(), IceRoute.BUDGET);
                assertEquals(IceRoute.Status.FOUND, result.status());
                full(board, result.route());
                int turns = turns(result.route());
                assertTrue(turns <= Integer.parseInt(row[1]) + 3, row[0] + " " + turns);
                ours += turns;
                odin += Integer.parseInt(row[1]);
                // Halfway, after any legal start, the rest is solved too.
                for (int k = 1; k < result.route().size() - 1; k += 3) {
                    var walked = Set.copyOf(result.route().subList(0, k + 1));
                    assertEquals(IceRoute.Status.FOUND, IceRoute.solve(board, result.route().get(k), walked,
                            IceRoute.BUDGET).status());
                }
            }
        }
        // Only the emptiest big square is too wide for the search: 18 or 19 turns where 16 are possible.
        assertTrue(ours <= odin + 8, ours + " turns against " + odin);
    }

    @Test
    void squareWithARowNotLoadedIsLeftOut() {
        for (var frame : RealRooms.frames()) {
            for (int last : new int[] {23, 24}) {
                var ice = new ArrayList<BlockSeen>();
                for (int[] square : SQUARES) {
                    for (int i = 0; i < square[2] * square[2]; i++) {
                        int z = square[1] + i / square[2];
                        if (z <= last) ice.add(block(RealRooms.at(frame, square[0] + i % square[2], square[3], z)));
                    }
                }
                var boards = IceScan.read(ice, p -> Optional.of("minecraft:air"), true, frame);
                assertEquals(List.of(3, 5), boards.stream().map(IceBoard::n).toList());
            }
        }
    }

    private static BlockSeen block(Vec3 p) {
        return new BlockSeen(IceScan.ICE, p, BlockSeen.Holder.PLACED, OptionalInt.empty());
    }

    private static void full(IceBoard board, List<Cell> route) {
        assertEquals(board.entry(), route.getFirst());
        assertEquals(board.exit(), route.getLast());
        assertEquals(route.size(), new HashSet<>(route).size());
        assertEquals(Collections.frequency(board.tiles(), IceBoard.Tile.FREE), route.size());
        for (int i = 1; i < route.size(); i++) {
            var a = route.get(i - 1);
            var b = route.get(i);
            assertEquals(1, Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()));
        }
    }

    private static int turns(List<Cell> route) {
        int turns = 0;
        for (int i = 2; i < route.size(); i++) {
            var a = route.get(i - 2);
            var b = route.get(i);
            if (a.x() != b.x() && a.z() != b.z()) turns++;
        }
        return turns;
    }
}
