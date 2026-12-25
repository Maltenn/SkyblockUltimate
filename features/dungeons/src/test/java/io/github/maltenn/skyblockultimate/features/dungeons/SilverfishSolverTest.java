package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.Dir.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.SilverfishSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.Cell;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;

class SilverfishSolverTest {
    private static SilverfishBoard board(int size, Set<Cell> exits, Cell... walls) {
        var free = new HashSet<Cell>();
        for (int x = 0; x < size; x++)
            for (int z = 0; z < size; z++) free.add(new Cell(x, z));
        free.removeAll(List.of(walls));
        return new SilverfishBoard(0, 0, size, size, 0, free, true, exits, true);
    }

    @Test
    void shortestPushCountAndBlockedHit() {
        var start = new Cell(2, 2);
        var wall = new Cell(2, 3);
        var b = board(5, Set.of(new Cell(4, 0)), wall);
        var path = solve(b, start).pushes();
        assertEquals(List.of(NORTH, EAST), path.stream().map(Push::dir).toList());
        assertEquals(wall, path.getFirst().hitCell());
        assertTrue(path.getFirst().hitBlocked());
        assertEquals(start, slide(b, start, SOUTH));
    }

    @Test
    void shorterDistanceBeatsNorthThenEastAndIsStable() {
        var b = board(7, Set.of(new Cell(6, 0), new Cell(6, 6)));
        for (int i = 0; i < 20; i++) {
            var path = solve(b, new Cell(3, 5)).pushes();
            assertEquals(List.of(EAST, SOUTH), path.stream().map(Push::dir).toList());
            assertEquals(new Cell(2, 5), path.getFirst().hitCell());
            assertFalse(path.getFirst().hitBlocked());
        }
    }

    @Test
    void passingAcrossGateIsOptional() {
        var gate = new Cell(2, 0);
        var b = board(5, Set.of(gate));
        var start = new Cell(0, 0);
        assertEquals(Status.NONE, solve(b, start, false).status());
        assertEquals(gate, solve(b, start, true).pushes().getFirst().to());
        assertEquals(Status.AT_EXIT, solve(b, gate).status());
    }

    /** Random boards against trying every order of hits, one hit more each round. */
    @Test
    void agreesWithTryingEverything() {
        var random = new Random(17);
        int planned = 0;
        for (int run = 0; run < 3000; run++) {
            int size = 4 + random.nextInt(14);
            var walls = new HashSet<Cell>();
            for (int i = random.nextInt(size * 2); i > 0; i--) walls.add(new Cell(random.nextInt(size), random.nextInt(size)));
            var from = new Cell(random.nextInt(size), random.nextInt(size));
            var exits = Set.of(new Cell(size / 2, 0), new Cell(size / 2 - 1, 0));
            walls.remove(from);
            walls.removeAll(exits);
            if (exits.contains(from)) continue;
            var b = board(size, exits, walls.toArray(Cell[]::new));
            Set<Cell> reached = Set.of(from);
            int hits = 0;
            while (Collections.disjoint(reached, exits) && hits <= size * size) {
                var next = new HashSet<Cell>(reached);
                for (var at : reached) {
                    for (int[] d : new int[][] {{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
                        int x = at.x(), z = at.z();
                        while (x + d[0] >= 0 && x + d[0] < size && z + d[1] >= 0 && z + d[1] < size
                                && !walls.contains(new Cell(x + d[0], z + d[1]))) {
                            x += d[0];
                            z += d[1];
                        }
                        next.add(new Cell(x, z));
                    }
                }
                if (next.equals(reached)) break;
                reached = next;
                hits++;
            }
            var result = solve(b, from);
            if (Collections.disjoint(reached, exits)) {
                assertEquals(Status.NONE, result.status());
                continue;
            }
            planned++;
            assertEquals(hits, result.pushes().size());
            var at = from;
            for (var push : result.pushes()) {
                assertEquals(at, push.from());
                at = slide(b, at, push.dir());
                assertEquals(at, push.to());
            }
            assertTrue(exits.contains(at));
        }
        assertTrue(planned > 500, "only " + planned);
    }

    @Test
    void largeBoard() {
        var b = board(32, Set.of(new Cell(31, 0)));
        assertTimeout(Duration.ofSeconds(1), () -> assertEquals(2, solve(b, new Cell(15, 15)).pushes().size()));
    }
}
