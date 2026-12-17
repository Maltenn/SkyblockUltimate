package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Exact minimax from the player's perspective. Depth is relative to this search's root. */
final class TicTacToeSolver {
    enum Cell { EMPTY, MINE, THEIRS }
    enum Outcome { WIN, DRAW, LOSS }
    record Answer(List<Integer> best, Outcome outcome, int plies) {}

    private record Move(int index, int traps, int dangers) {
        int preference() {
            return index == 4 ? 0 : index % 2 == 0 ? 1 : 2;
        }
    }

    private static final int[][] LINES = {
            {0,1,2}, {3,4,5}, {6,7,8}, {0,3,6}, {1,4,7}, {2,5,8}, {0,4,8}, {2,4,6}
    };

    private final Map<Integer, Integer> scores = new HashMap<>();

    static Cell winner(List<Cell> board) {
        for (int[] line : LINES) {
            Cell first = board.get(line[0]);
            if (first != EMPTY && first == board.get(line[1]) && first == board.get(line[2])) {
                return first;
            }
        }
        return EMPTY;
    }

    static boolean full(List<Cell> board) {
        return !board.contains(EMPTY);
    }

    static boolean completes(List<Cell> board, int index, Cell side) {
        var copy = new ArrayList<>(board);
        copy.set(index, side);
        return winner(copy) == side;
    }

    static Answer solve(List<Cell> board) {
        return solve(board, MINE);
    }

    static Answer solve(List<Cell> board, Cell turn) {
        var search = new TicTacToeSolver();
        var cells = new ArrayList<>(board);
        int score = search.value(cells, turn, 0);
        var moves = new ArrayList<Move>();
        if (turn == MINE && winner(board) == EMPTY) {
            for (int i = 0; i < 9; i++) {
                if (cells.get(i) == EMPTY) {
                    cells.set(i, MINE);
                    if (search.value(cells, THEIRS, 1) == score) {
                        moves.add(search.rank(cells, i));
                    }
                    cells.set(i, EMPTY);
                }
            }
        }
        moves.sort(Comparator.comparingInt(Move::traps).reversed().thenComparingInt(Move::dangers)
                .thenComparingInt(Move::preference).thenComparingInt(Move::index));
        int plies = score == 0 ? (int) board.stream().filter(c -> c == EMPTY).count() : 10 - Math.abs(score);
        return new Answer(moves.stream().map(Move::index).toList(),
                score > 0 ? Outcome.WIN : score < 0 ? Outcome.LOSS : Outcome.DRAW, plies);
    }

    private Move rank(List<Cell> board, int index) {
        int traps = 0;
        int dangers = 0;
        if (winner(board) == EMPTY) {
            for (int i = 0; i < 9; i++) {
                if (board.get(i) == EMPTY) {
                    board.set(i, THEIRS);
                    int reply = value(board, MINE, 2);
                    board.set(i, EMPTY);
                    if (reply > 0) {
                        traps++;
                    } else if (reply < 0) {
                        dangers++;
                    }
                }
            }
        }
        return new Move(index, traps, dangers);
    }

    private int value(List<Cell> board, Cell turn, int depth) {
        // Within one search the number of occupied cells fixes both depth and turn.
        int key = 0;
        for (Cell cell : board) {
            key = key * 3 + cell.ordinal();
        }
        Integer cached = scores.get(key);
        if (cached != null) {
            return cached;
        }
        Cell won = winner(board);
        if (won != EMPTY) {
            return won == MINE ? 10 - depth : depth - 10;
        }
        if (full(board)) {
            return 0;
        }
        int best = turn == MINE ? -11 : 11;
        for (int i = 0; i < 9; i++) {
            if (board.get(i) == EMPTY) {
                board.set(i, turn);
                int next = value(board, turn == MINE ? THEIRS : MINE, depth + 1);
                board.set(i, EMPTY);
                best = turn == MINE ? Math.max(best, next) : Math.min(best, next);
            }
        }
        scores.put(key, best);
        return best;
    }
}
