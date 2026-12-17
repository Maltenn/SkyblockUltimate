package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Cell;
import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Tile;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** At most 49 cells, so both the frontier and the remaining board fit in one long. */
final class IceRoute {
    static final int BUDGET = 200_000;
    enum Status { FOUND, NONE, BUDGET }
    record Result(Status status, List<Cell> route, int steps) {}

    static Result solve(IceBoard board, Cell from, Set<Cell> walked, int budget) {
        if (board.tile(from) == Tile.BLOCKED) return new Result(Status.NONE, List.of(), 0);
        int n = board.n();
        long open = 1L << from.index(n);
        for (int i = 0; i < n * n; i++) {
            if (board.tiles().get(i) == Tile.FREE && !walked.contains(new Cell(i % n, i / n))) open |= 1L << i;
        }
        int end = board.exit().index(n);
        // Odd widths make row-major index parity the chessboard colour.
        int difference = 2 * Long.bitCount(open & 0x5555555555555555L) - Long.bitCount(open);
        if ((open & (1L << end)) == 0 || difference != 1 - (from.index(n) & 1) - (end & 1)) {
            return new Result(Status.NONE, List.of(), 0);
        }
        var search = new IceRoute(n, end, budget);
        Status status = search.visit(from.index(n), open, 0);
        var path = new ArrayList<Cell>();
        if (status == Status.FOUND) {
            for (int i = 0; i < Long.bitCount(open); i++) {
                int index = search.path[i];
                path.add(new Cell(index % n, index / n));
            }
        }
        return new Result(status, List.copyOf(path), search.steps);
    }

    private final int end;
    private final int budget;
    private final long[] neighbours;
    private final int[] path;
    private int steps;

    private IceRoute(int n, int end, int budget) {
        this.end = end;
        this.budget = budget;
        path = new int[n * n];
        neighbours = new long[n * n];
        for (int i = 0; i < neighbours.length; i++) {
            if (i >= n) neighbours[i] |= 1L << (i - n);
            if (i % n > 0) neighbours[i] |= 1L << (i - 1);
            if (i % n < n - 1) neighbours[i] |= 1L << (i + 1);
            if (i + n < n * n) neighbours[i] |= 1L << (i + n);
        }
    }

    private Status visit(int at, long open, int depth) {
        if (steps >= budget) return Status.BUDGET;
        steps++;
        path[depth] = at;
        long rest = open & ~(1L << at);
        if (at == end) return rest == 0 ? Status.FOUND : Status.NONE;
        long choices = neighbours[at] & rest;
        if (rest != (1L << end)) choices &= ~(1L << end);
        if (choices == 0 || !connected(rest)) return Status.NONE;

        // Lowest onward degree first. Equal degrees keep row-major order (north, west, east, south).
        while (choices != 0) {
            int best = -1, degree = 5;
            for (long bits = choices; bits != 0; bits &= bits - 1) {
                int next = Long.numberOfTrailingZeros(bits);
                int count = Long.bitCount(neighbours[next] & rest);
                if (count < degree) {
                    degree = count;
                    best = next;
                }
            }
            var result = visit(best, rest, depth + 1);
            if (result != Status.NONE) return result;
            choices &= ~(1L << best);
        }
        return Status.NONE;
    }

    private boolean connected(long rest) {
        long frontier = 1L << end;
        long unseen = rest & ~frontier;
        while (frontier != 0) {
            int i = Long.numberOfTrailingZeros(frontier);
            frontier &= frontier - 1;
            long adjacent = neighbours[i] & rest;
            if (i != end && adjacent == 0) return false;
            frontier |= adjacent & unseen;
            unseen &= ~adjacent;
        }
        return unseen == 0;
    }
}
