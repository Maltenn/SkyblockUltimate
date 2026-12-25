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
        if (chest) {
            var goal = board.toWorldDirection(BoulderSolver.Push.FORWARD);
            result.add(block("chest", board.cellCentre(0, 3).add(5 * goal.x() - .5, -.5, 5 * goal.z() - .5)));
        }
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

    /** The boards Odin (BSD-3) knows, on their real place in the room. */
    @Test
    void knownBoardsInEveryRotation() throws java.io.IOException {
        var rows = PuzzleData.rows("boulder");
        assertEquals(8, rows.size());
        for (var frame : RealRooms.frames()) {
            var at = BoulderBoard.in(frame).on(65);
            assertEquals(RealRooms.at(frame, 24, 66, 24).add(.5, .5, .5), at.cellCentre(0, 0));
            assertEquals(RealRooms.at(frame, 6, 66, 6).add(.5, .5, .5), at.cellCentre(6, 6));
            for (var row : rows) {
                var real = at.with(BoulderBoard.parse((row[0] + "0000000").replace('0', '.').replace('1', '#')).boxes());
                var seen = blocks(real, true);
                var door = RealRooms.at(frame, 15, 65, 4);
                var known = BoulderScan.read(seen, door, BoulderScan.Memory.EMPTY, BoulderBoard.in(frame), Set.of());
                assertEquals(real, known.board().orElseThrow());
                assertEquals(real, BoulderScan.read(seen, door, BoulderScan.Memory.EMPTY).board().orElseThrow(),
                        "found from the chest alone");
                var plan = BoulderSolver.solve(real);
                assertEquals(BoulderSolver.Status.PLAN, plan.status());
                assertTrue(plan.presses().size() < row.length, real.text());
                follow(real, plan);
                // The same board by the plain rules alone, as after a push of a teammate.
                var plain = BoulderSolver.search(real);
                assertEquals(BoulderSolver.Status.PLAN, plain.status());
                follow(real, plain);
            }
        }
    }

    /** Every press has its button in reach, and the last one opens the way. */
    private static void follow(BoulderBoard board, BoulderSolver.Result plan) {
        int presses = 0;
        while (plan.status() != BoulderSolver.Status.OPEN) {
            assertEquals(BoulderSolver.Status.PLAN, plan.status());
            assertTrue(++presses < 10);
            var p = plan.presses().getFirst();
            assertTrue(board.has(p.row(), p.col()));
            assertTrue(reached(board).contains((p.row() - p.push().dr) * 7 + p.col() - p.push().dc));
            long to = 1L << ((p.row() + p.push().dr) * 7 + p.col() + p.push().dc);
            if (!plan.known()) assertEquals(0, board.boxes() & to);
            var next = board.with(board.boxes() & ~(1L << (p.row() * 7 + p.col())) | to);
            plan = plan.follow(board, next);
            board = next;
        }
        assertTrue(plan.path().size() >= 7);
    }

    private static Set<Integer> reached(BoulderBoard board) {
        var open = new ArrayDeque<Integer>();
        var seen = new HashSet<Integer>();
        for (int c = 0; c < 7; c++) {
            seen.add(49 + c);
            open.add(49 + c);
        }
        while (!open.isEmpty()) {
            int at = open.poll();
            for (var step : BoulderSolver.Push.values()) {
                int r = at / 7 + step.dr, c = at % 7 + step.dc;
                if (r >= 0 && r < 7 && c >= 0 && c < 7 && !board.has(r, c) && seen.add(r * 7 + c)) open.add(r * 7 + c);
            }
        }
        return seen;
    }

    /** A chunk that is not there yet looks like an empty floor. */
    @Test
    void aMissingChunkIsNoEmptyFloor() {
        var b = walls();
        var all = blocks(b, true);
        var there = all.stream().filter(p -> p.position().x() < 16).toList();
        var missing = Set.of(new BoulderScan.Point(1, 0), new BoulderScan.Point(1, 1));
        var door = b.cellCentre(7, 3);
        for (var known : new BoulderBoard[] {b, null}) {
            var first = BoulderScan.read(there, door, BoulderScan.Memory.EMPTY, known, missing);
            assertEquals("reading", first.status());
            // Beside the board: the near half is read again, the far one was never seen.
            assertEquals("reading", BoulderScan.read(there, new Vec3(-20, 1, 10), first.memory(), known, missing).status());
            assertEquals(b, BoulderScan.read(all, door, first.memory(), known, Set.of()).board().orElseThrow());
        }
        assertNotEquals(b, BoulderScan.read(there, door, BoulderScan.Memory.EMPTY, b, Set.of()).board().orElseThrow(),
                "what it took for the board before");
    }
}
