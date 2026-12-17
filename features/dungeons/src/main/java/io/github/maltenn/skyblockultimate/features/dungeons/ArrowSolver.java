package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** Each cell is one bit of a 25-bit mask. Search only when the layout changes. */
final class ArrowSolver {
    private record Direction(int dy, int dx, int rotation) {
        int neighbor(int i) {
            int row = i / 5 + dy, col = i % 5 + dx;
            return row < 0 || row >= 5 || col < 0 || col >= 5 ? -1 : row * 5 + col;
        }
    }

    private static final List<Direction> DIRECTIONS = List.of(
            new Direction(-1, 0, 7), new Direction(0, 1, 1),
            new Direction(1, 0, 3), new Direction(0, -1, 5));

    static boolean cardinal(int rotation) {
        for (var dir : DIRECTIONS) if (dir.rotation() == rotation) return true;
        return false;
    }

    record Result(Map<Integer, Set<Integer>> targets, boolean exact, boolean limited) {
        Result(Map<Integer, Set<Integer>> targets, boolean exact) {
            this(targets, exact, false);
        }

        int clicks(int cell, int current) {
            int best = 8;
            for (int target : targets.get(cell)) best = Math.min(best, (target - current + 8) % 8);
            return best;
        }
    }

    static final Result NONE = new Result(Map.of(), false);
    static final Result LIMIT = new Result(Map.of(), false, true);

    private final int[] choices = new int[25];
    private final int[] next = new int[25];
    private final int[] rotation = new int[25];
    private final Map<Integer, Set<Integer>> targets = new TreeMap<>();
    private int steps, solutions;

    static Result solve(ArrowBoard board) {
        return new ArrowSolver().search(board.layout());
    }

    private Result search(String layout) {
        Arrays.fill(next, -1);
        int arrows = 0, fed = 0;
        for (int i = 0; i < 25; i++) {
            char kind = layout.charAt(i);
            if (kind != 'S' && kind != 'A') continue;
            for (var dir : DIRECTIONS) {
                int j = dir.neighbor(i);
                if (j < 0) continue;
                char neighbor = layout.charAt(j);
                if (neighbor == 'A' || kind == 'A' && neighbor == 'E') choices[i] |= 1 << j;
            }
            if (choices[i] == 0) return NONE;
            if (kind == 'S') fed |= choices[i];
            else {
                arrows |= 1 << i;
                targets.put(i, new TreeSet<>());
            }
        }
        if (!visit(arrows, arrows & ~fed)) return LIMIT;
        if (solutions == 0) return NONE;
        targets.replaceAll((i, set) -> Collections.unmodifiableSet(set));
        return new Result(Collections.unmodifiableMap(targets), solutions == 1);
    }

    // Without cycles all paths terminate at ends. Every arrow must have an incoming
    // edge from a start or another arrow, so tracing backwards always reaches a start.
    private boolean visit(int remaining, int unfed) {
        if (Integer.bitCount(unfed) > Integer.bitCount(remaining)) return true;
        if (remaining == 0) {
            targets.forEach((i, set) -> set.add(rotation[i]));
            return ++solutions < 64;
        }

        // A still-unfed arrow with only one possible predecessor forces that edge.
        int cell = Integer.numberOfTrailingZeros(remaining);
        int options = choices[cell];
        for (int bits = unfed; bits != 0; bits &= bits - 1) {
            int dest = Integer.numberOfTrailingZeros(bits);
            int sources = choices[dest] & remaining;
            if (sources == 0) return true;
            if (Integer.bitCount(sources) == 1) {
                cell = Integer.numberOfTrailingZeros(sources);
                options = 1 << dest;
                break;
            }
        }

        for (var dir : DIRECTIONS) {
            int dest = dir.neighbor(cell);
            if (dest < 0 || (options & (1 << dest)) == 0) continue;
            if (++steps >= 50_000) return false;
            int tail = dest;
            while (next[tail] >= 0) tail = next[tail];
            if (tail == cell) continue;
            next[cell] = dest;
            rotation[cell] = dir.rotation();
            if (!visit(remaining & ~(1 << cell), unfed & ~(1 << dest))) return false;
            next[cell] = -1;
        }
        return true;
    }
}
