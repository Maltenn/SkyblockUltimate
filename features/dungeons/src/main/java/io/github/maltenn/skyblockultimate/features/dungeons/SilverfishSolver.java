package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.SilverfishBoard.*;
import java.util.*;

final class SilverfishSolver {
    // Flip if a recording shows that merely crossing the gate solves the puzzle.
    static final boolean PASS_THROUGH = false;

    enum Status { PLAN, NONE, AT_EXIT }
    record Push(Dir dir, Cell from, Cell to, Cell hitCell, boolean hitBlocked) {}
    record Result(Status status, List<Push> pushes) {
        Result advance() {
            return pushes.size() == 1 ? AT_EXIT : new Result(Status.PLAN, pushes.subList(1, pushes.size()));
        }
    }

    private static final Result AT_EXIT = new Result(Status.AT_EXIT, List.of());
    private static final Result NONE = new Result(Status.NONE, List.of());

    static Cell slide(SilverfishBoard board, Cell from, Dir dir) {
        return slide(board, from, dir, PASS_THROUGH);
    }

    private static Cell slide(SilverfishBoard board, Cell from, Dir dir, boolean crossing) {
        Cell at = from;
        while (board.open(at.step(dir))) {
            at = at.step(dir);
            if (crossing && board.exits().contains(at)) break;
        }
        return at;
    }

    private record Stop(Cell cell, int distance, Stop parent, Dir dir) {
        Result path(SilverfishBoard board) {
            var pushes = new ArrayDeque<Push>();
            for (Stop s = this; s.parent != null; s = s.parent) {
                Cell from = s.parent.cell;
                Cell hit = from.step(s.dir.opposite());
                pushes.addFirst(new Push(s.dir, from, s.cell, hit, !board.open(hit)));
            }
            return new Result(Status.PLAN, List.copyOf(pushes));
        }
    }

    static Result solve(SilverfishBoard board, Cell from) {
        return solve(board, from, PASS_THROUGH);
    }

    static Result solve(SilverfishBoard board, Cell from, boolean crossing) {
        if (!board.open(from)) return NONE;
        if (board.exits().contains(from)) return AT_EXIT;
        var visited = new HashSet<Cell>();
        visited.add(from);
        Collection<Stop> layer = List.of(new Stop(from, 0, null, null));
        while (!layer.isEmpty()) {
            // Each layer has equal push count. Reinsert shorter replacements to preserve
            // lexicographic direction order among the surviving paths.
            var next = new LinkedHashMap<Cell, Stop>();
            for (Stop start : layer) {
                for (Dir dir : Dir.values()) {
                    Cell end = slide(board, start.cell, dir, crossing);
                    if (visited.contains(end)) continue;
                    int distance = start.distance + Math.abs(end.x() - start.cell.x())
                            + Math.abs(end.z() - start.cell.z());
                    Stop old = next.get(end);
                    if (old == null || old.distance > distance) {
                        next.remove(end);
                        next.put(end, new Stop(end, distance, start, dir));
                    }
                }
            }
            Stop goal = null;
            for (Stop stop : next.values()) {
                if (board.exits().contains(stop.cell) && (goal == null || stop.distance < goal.distance))
                    goal = stop;
            }
            if (goal != null) return goal.path(board);
            visited.addAll(next.keySet());
            layer = next.values();
        }
        return NONE;
    }

    private SilverfishSolver() {}
}
