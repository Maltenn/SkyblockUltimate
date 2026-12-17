package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowBoardTest.grid;
import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ArrowSolverTest {
    @Test
    void bendAndWrap() {
        var result = solve(grid("S00", "..0", "..E"));
        assertTrue(result.exact());
        assertEquals(Map.of(1, Set.of(1), 2, Set.of(3), 7, Set.of(3)), result.targets());
        assertEquals(2, result.clicks(1, 7));
        assertEquals(Set.of(5), solve(grid("E0S")).targets().get(1));
        assertEquals(Set.of(7), solve(grid("E", "0", "S")).targets().get(5));
    }

    @Test
    void sharedEnd() {
        assertEquals(Map.of(1, Set.of(3)), solve(grid("S0S", ".E.")).targets());
    }

    @Test
    void ambiguousOnlyWhereSolutionsDiffer() {
        var board = grid("E0E", ".S.", ".0.", ".E.");
        var result = solve(board);
        assertFalse(result.exact());
        assertEquals(Map.of(1, Set.of(1, 5), 11, Set.of(3)), result.targets());
        assertEquals(2, result.clicks(1, 3));
        assertEquals(result, solve(board));
        for (var targets : result.targets().values()) {
            assertTrue(targets.stream().allMatch(i -> i % 2 == 1));
        }
    }

    @Test
    void rejectsOrphansLoopsAndIsolatedStarts() {
        assertEquals(NONE, solve(grid("S0E", "...", "00.")));
        assertEquals(NONE, solve(grid("S00", "...", "E..")));
        assertEquals(NONE, solve(grid("S0E.S")));
        assertEquals(NONE, solve(grid("S0E0")));
    }

    @Test
    void boundedSearchNeverReportsPartialCertainty() {
        var board = grid("S0000", "00000", "00000", "00000", "0000E");
        assertEquals(LIMIT, solve(board));
        assertEquals(LIMIT, solve(board));
    }
}
