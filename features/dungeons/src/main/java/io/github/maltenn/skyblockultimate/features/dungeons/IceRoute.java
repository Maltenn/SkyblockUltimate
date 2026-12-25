package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Cell;
import io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.Tile;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** At most 49 cells, so both the frontier and the remaining board fit in one long. */
final class IceRoute {
    static final int BUDGET = 200_000;
    /** Steps spent on fewer turns once a way is found. */
    static final int POLISH = 9_000;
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
        Status status = search.visit(from.index(n), open, 0, 0, 0);
        if (search.best < Integer.MAX_VALUE && status == Status.BUDGET) {
            // The first choices were not exhausted. From the other end they are the last ones.
            var back = new IceRoute(n, from.index(n), POLISH);
            back.best = search.best;
            back.visit(end, open, 0, 0, 0);
            if (back.best < search.best) {
                for (int i = 0, last = Long.bitCount(open) - 1; i <= last; i++) search.found[i] = back.found[last - i];
            }
            search.steps += back.steps;
        }
        if (search.best < Integer.MAX_VALUE) status = Status.FOUND;
        var path = new ArrayList<Cell>();
        if (status == Status.FOUND) {
            for (int i = 0; i < Long.bitCount(open); i++) {
                int index = search.found[i];
                path.add(new Cell(index % n, index / n));
            }
        }
        return new Result(status, List.copyOf(path), search.steps);
    }

    private final int end;
    private final int n;
    private final long left;
    private final long right;
    private int budget;
    private int best = Integer.MAX_VALUE;
    private final long[] neighbours;
    private final int[] path;
    private final int[] found;
    private int steps;

    private IceRoute(int n, int end, int budget) {
        this.end = end;
        this.n = n;
        long column = 0;
        for (int i = 0; i < n; i++) column |= 1L << (i * n);
        left = column;
        right = column << (n - 1);
        this.budget = budget;
        path = new int[n * n];
        found = new int[n * n];
        neighbours = new long[n * n];
        for (int i = 0; i < neighbours.length; i++) {
            if (i >= n) neighbours[i] |= 1L << (i - n);
            if (i % n > 0) neighbours[i] |= 1L << (i - 1);
            if (i % n < n - 1) neighbours[i] |= 1L << (i + 1);
            if (i + n < n * n) neighbours[i] |= 1L << (i + n);
        }
    }

    /** Looks at every way with fewer turns than the best so far. {@code step} is the last move, 0 at the start. */
    private Status visit(int at, long open, int depth, int step, int turns) {
        if (turns >= best) return Status.NONE;
        if (steps >= budget) return Status.BUDGET;
        steps++;
        path[depth] = at;
        long rest = open & ~(1L << at);
        if (at == end) {
            if (rest != 0) return Status.NONE;
            budget = Math.min(budget, steps + POLISH);
            best = turns;
            System.arraycopy(path, 0, found, 0, depth + 1);
            return Status.NONE;
        }
        long choices = neighbours[at] & rest;
        if (rest != (1L << end)) choices &= ~(1L << end);
        if (choices == 0 || turns + corners(rest, at) >= best || !connected(rest)) return Status.NONE;

        // Lowest onward degree first. Of equal degrees going straight on, then row-major order.
        while (choices != 0) {
            int pick = -1, degree = Integer.MAX_VALUE;
            for (long bits = choices; bits != 0; bits &= bits - 1) {
                int next = Long.numberOfTrailingZeros(bits);
                int count = 2 * Long.bitCount(neighbours[next] & rest) + (next - at == step ? 0 : 1);
                if (count < degree) {
                    degree = count;
                    pick = next;
                }
            }
            var result = visit(pick, rest, depth + 1, pick - at,
                    step == 0 || pick - at == step ? turns : turns + 1);
            if (result != Status.NONE) return result;
            choices &= ~(1L << pick);
        }
        return Status.NONE;
    }

    /** Cells that no straight line can cross any more. Each will cost a turn. */
    private int corners(long rest, int at) {
        long open = rest | 1L << at;
        long across = (open & ~left) >>> 1 & (open & ~right) << 1;
        long down = open >>> n & open << n;
        return Long.bitCount(rest & ~(1L << end) & ~across & ~down);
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
