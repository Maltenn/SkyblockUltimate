package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PaneSolverTest {
    static PaneBoard.Board grid(int height, int width, long lit, int hole) {
        var cells = new ArrayList<PaneBoard.Cell>();
        int count = 0;
        for (int i = 0; i < height * width; i++) {
            if (i == hole) continue;
            int row = i / width;
            int column = i % width;
            boolean on = (lit & (1L << cells.size())) != 0;
            cells.add(new PaneBoard.Cell(row * 9 + column, row, column, on));
            if (on) count++;
        }
        return new PaneBoard.Board(cells, count, cells.size());
    }

    private long simulate(PaneBoard.Board board, Set<Integer> clicks) {
        long result = 0;
        for (int i = 0; i < board.total(); i++) {
            var cell = board.cells().get(i);
            boolean lit = cell.lit();
            for (int slot : clicks) {
                int diff = Math.abs(slot - cell.slot());
                if (diff == 0 || diff == 9 || (diff == 1 && slot / 9 == cell.row())) lit = !lit;
            }
            if (lit) result |= 1L << i;
        }
        return result;
    }

    @Test
    void singleAndTies() {
        assertEquals(Set.of(1, 9), PaneSolver.solve(grid(2, 2, 9, -1), PaneRule.SINGLE).orElseThrow());
        assertEquals(Set.of(), PaneSolver.solve(grid(2, 2, 15, -1), PaneRule.SINGLE).orElseThrow());
        assertEquals(Set.of(0), PaneSolver.solve(grid(1, 2, 0, -1), PaneRule.CROSS).orElseThrow());
    }

    @Test
    void simulateEveryThreeByFiveAnswer() {
        for (int lit = 0; lit < 1 << 15; lit++) {
            var board = grid(3, 5, lit, -1);
            PaneSolver.solve(board, PaneRule.CROSS).ifPresent(answer ->
                    assertEquals(0x7fff, simulate(board, answer)));
        }
        var large = grid(6, 9, 0, -1);
        assertEquals((1L << 54) - 1, simulate(large, PaneSolver.solve(large, PaneRule.CROSS).orElseThrow()));
    }

    @Test
    void singularPairCannotLightJustOne() {
        var pair = grid(1, 2, 1, -1);
        for (var clicks : List.of(Set.<Integer>of(), Set.of(0), Set.of(1), Set.of(0, 1))) {
            assertNotEquals(3, simulate(pair, clicks));
        }
        assertTrue(PaneSolver.solve(pair, PaneRule.CROSS).isEmpty());
    }

    @Test
    void minimumForEveryStateWithAndWithoutHole() {
        for (int hole : List.of(-1, 5)) {
            var blank = grid(3, 4, 0, hole);
            int full = (1 << blank.total()) - 1;
            var minimum = new HashMap<Long, Integer>();
            for (int mask = 0; mask <= full; mask++) {
                var clicks = new java.util.HashSet<Integer>();
                for (int i = 0; i < blank.total(); i++) {
                    if ((mask & (1 << i)) != 0) clicks.add(blank.cells().get(i).slot());
                }
                minimum.merge(full ^ simulate(blank, clicks), clicks.size(), Math::min);
            }
            for (long lit = 0; lit <= full; lit++) {
                var board = grid(3, 4, lit, hole);
                var answer = PaneSolver.solve(board, PaneRule.CROSS);
                assertEquals(minimum.get(lit), answer.map(Set::size).orElse(null));
                answer.ifPresent(clicks -> assertEquals(full, simulate(board, clicks)));
            }
        }
    }
}
