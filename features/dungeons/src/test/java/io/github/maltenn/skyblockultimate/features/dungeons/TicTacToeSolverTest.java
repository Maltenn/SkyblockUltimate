package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class TicTacToeSolverTest {
    private static Answer play(String position) {
        return solve(position.replace("/", "").chars().mapToObj(c -> switch (c) {
            case 'M' -> MINE;
            case 'T' -> THEIRS;
            case '.' -> EMPTY;
            default -> throw new IllegalArgumentException(position);
        }).toList());
    }

    @Test
    void aiCentreMeansCorner() {
        assertEquals(new Answer(List.of(0, 2, 6, 8), DRAW, 8), play(".../.T./..."));
    }

    @Test
    void aiCornerMeansCentre() {
        assertEquals(new Answer(List.of(4), DRAW, 8), play("T../.../..."));
    }

    @Test
    void aiEdgeOptions() {
        assertEquals(new Answer(List.of(0, 2, 4, 7), DRAW, 8), play(".T./.../..."));
    }

    @Test
    void takeTheWin() {
        assertEquals(new Answer(List.of(2), WIN, 1), play("MM./TT./T.."));
    }

    @Test
    void blockTheLine() {
        assertEquals(new Answer(List.of(2), DRAW, 6), play("TT./.M./..."));
    }

    @Test
    void oppositeCornersNeedAnEdge() {
        assertEquals(new Answer(List.of(1, 3, 5, 7), DRAW, 6), play("T../.M./..T"));
    }

    @Test
    void lostPositionDelaysTheLoss() {
        // Block the diagonal now to survive two more plies before the inevitable fork.
        assertEquals(new Answer(List.of(8), LOSS, 4), play("T../MT./..."));
        // Once both lines are open, every move loses on the next reply.
        var fork = play("TT./MT./.M.");
        assertEquals(LOSS, fork.outcome());
        assertEquals(2, fork.plies());
        assertEquals(4, fork.best().size());
    }

    @Test
    void trapsBreakTies() {
        // 0 leaves three losing replies, 4 only one and 7 none.
        assertEquals(0, play(".T./.../...").best().getFirst());
    }

    @Test
    void finishedGameHasNoMove() {
        assertEquals(new Answer(List.of(), LOSS, 0), play("TTT/M.M/..."));
        assertEquals(new Answer(List.of(), WIN, 0), play("MMM/TT./T.."));
        assertEquals(new Answer(List.of(), DRAW, 0), play("TMT/TMM/MTT"));
    }

    @Test
    void neverLosesAgainstAnyPlay() {
        assertTrue(reply(new ArrayList<>(Collections.nCopies(9, EMPTY))) > 100);
        assertTrue(follow(new ArrayList<>(Collections.nCopies(9, EMPTY))) > 100);
    }

    /** Every move the other side can make. Returns the games that were played to the end. */
    private static int reply(List<Cell> board) {
        assertNotEquals(THEIRS, TicTacToeSolver.winner(board));
        if (TicTacToeSolver.winner(board) == MINE || TicTacToeSolver.full(board)) return 1;
        int games = 0;
        for (int i = 0; i < 9; i++) {
            if (board.get(i) != EMPTY) continue;
            board.set(i, THEIRS);
            games += follow(board);
            board.set(i, EMPTY);
        }
        return games;
    }

    /** Every move we call best. */
    private static int follow(List<Cell> board) {
        assertNotEquals(THEIRS, TicTacToeSolver.winner(board));
        if (TicTacToeSolver.full(board)) return 1;
        int games = 0;
        for (int i : TicTacToeSolver.solve(board).best()) {
            board.set(i, MINE);
            games += reply(board);
            board.set(i, EMPTY);
        }
        return games;
    }

    @Test
    void deterministicOrder() {
        assertEquals(play(".../.../.T."), play(".../.../.T."));
    }
}
