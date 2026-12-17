package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

final class PaneSolver {
    private PaneSolver() {}

    static Optional<Set<Integer>> solve(PaneBoard.Board board, PaneRule rule) {
        long answer = board.slots() ^ board.litMask();
        if (rule == PaneRule.CROSS) {
            answer = solveCross(board);
            if (answer < 0) return Optional.empty();
        }
        var slots = new HashSet<Integer>();
        for (var cell : board.cells()) {
            if ((answer & cell.bit()) != 0) slots.add(cell.slot());
        }
        return Optional.of(Set.copyOf(slots));
    }

    // Slot bits are click variables. The sign bit holds the required change for this cell.
    private static long solveCross(PaneBoard.Board board) {
        long[] rows = new long[board.total()];
        int index = 0;
        for (var cell : board.cells()) {
            rows[index++] = board.cross(cell) | (cell.lit() ? 0 : Long.MIN_VALUE);
        }

        long[] pivots = new long[rows.length];
        int rank = 0;
        long free = board.slots();
        for (var cell : board.cells()) {
            long bit = cell.bit();
            int pivot = rank;
            while (pivot < rows.length && (rows[pivot] & bit) == 0) pivot++;
            if (pivot == rows.length) continue;
            long row = rows[pivot];
            rows[pivot] = rows[rank];
            rows[rank] = row;
            for (int i = 0; i < rows.length; i++) {
                if (i != rank && (rows[i] & bit) != 0) rows[i] ^= row;
            }
            pivots[rank++] = bit;
            free ^= bit;
        }
        for (int i = rank; i < rows.length; i++) {
            if (rows[i] < 0) return -1;
        }

        // Reduced rows determine pivot clicks for any assignment of the free clicks.
        long best = assignment(rows, pivots, rank, 0);
        if (Long.bitCount(free) > 12) return best;
        for (long choice = free; choice != 0; choice = (choice - 1) & free) {
            long candidate = assignment(rows, pivots, rank, choice);
            int delta = Long.bitCount(candidate) - Long.bitCount(best);
            long firstDifference = Long.lowestOneBit(candidate ^ best);
            if (delta < 0 || (delta == 0 && (candidate & firstDifference) != 0)) best = candidate;
        }
        return best;
    }

    private static long assignment(long[] rows, long[] pivots, int rank, long choice) {
        long answer = choice;
        for (int i = 0; i < rank; i++) {
            boolean flipped = (Long.bitCount(rows[i] & choice) & 1) != 0;
            if (flipped != (rows[i] < 0)) answer |= pivots[i];
        }
        return answer;
    }
}
