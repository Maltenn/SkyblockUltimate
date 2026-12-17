package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BoulderSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BoulderSolverTest {
    @Test
    void open() {
        var result = solve(BoulderBoard.parse(".".repeat(49)));
        assertEquals(Status.OPEN, result.status());
        assertTrue(result.presses().isEmpty());
        assertEquals(List.of(42, 35, 28, 21, 14, 7, 0), result.path());
    }

    @Test
    void onlyOneReachableButtonInWall() {
        var board = BoulderBoard.parse("""
                .......
                .......
                ...#...
                ###.###
                .......
                .......
                .......
                """);
        var result = solve(board);
        assertEquals(List.of(new Press(2, 3, Push.FORWARD)), result.presses());
        assertEquals(Status.OPEN, result.advance().status());
        assertEquals(result, solve(BoulderBoard.parse(board.text())));
    }

    @Test
    void solidWallNeedsASecondPushToStepAside() {
        var board = BoulderBoard.parse(".".repeat(21) + "#######" + ".".repeat(21));
        assertEquals(2, solve(board).presses().size());
    }

    @Test
    void walkRoundToPushSideways() {
        // Only exit is above the central box. The box cannot be pushed forward
        // without covering the exit, but one side push opens the column.
        var board = BoulderBoard.parse("""
                ###.###
                ##.#.##
                ##..###
                .......
                .......
                .......
                .......
                """);
        assertEquals(List.of(new Press(1, 3, Push.RIGHT)), solve(board).presses());
    }

    @Test
    void noOffBoardPushEvenWhenItWouldWin() {
        assertEquals(Status.NO_ROUTE, solve(BoulderBoard.parse("#######" + ".".repeat(42))).status());
        assertEquals(Status.NO_ROUTE, solve(BoulderBoard.parse("#".repeat(49))).status());
        var dense = BoulderBoard.parse("#######".repeat(5) + ".......#######");
        assertEquals(Status.NO_ROUTE, solve(dense).status());
    }

    @Test
    void entryWallFirstOfTwoNecessaryPushes() {
        var board = BoulderScanTest.walls();
        var result = solve(board);
        assertEquals(List.of(new Press(4, 0, Push.FORWARD), new Press(1, 6, Push.FORWARD)), result.presses());
        for (int i = 0; i < 10; i++) assertEquals(result, solve(board));
    }
}
