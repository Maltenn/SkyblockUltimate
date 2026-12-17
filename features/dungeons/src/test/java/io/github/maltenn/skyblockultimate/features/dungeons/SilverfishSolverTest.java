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

    @Test
    void largeBoard() {
        var b = board(32, Set.of(new Cell(31, 0)));
        assertTimeout(Duration.ofSeconds(1), () -> assertEquals(2, solve(b, new Cell(15, 15)).pushes().size()));
    }
}
