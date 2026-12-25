package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BoulderSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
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

    /** Random boards against a plain search over boxes and the player's own steps. */
    @Test
    void agreesWithWalkingEverywhere() {
        var random = new Random(5);
        int planned = 0;
        for (int run = 0; run < 400; run++) {
            var cells = new StringBuilder();
            // The far rows stay thinner, as walls there would leave nothing to compare.
            for (int i = 0; i < 42; i++) cells.append(random.nextInt(10) < (run % 2 == 0 ? 5 : 4) ? '#' : '.');
            var board = BoulderBoard.parse(cells + ".......");
            var result = BoulderSolver.search(board);
            if (result.status() == Status.LIMIT) continue;
            int expected = walk(board.boxes(), result.status() == Status.NO_ROUTE ? 200_000 : Integer.MAX_VALUE);
            if (result.status() == Status.NO_ROUTE) {
                assertEquals(-1, expected, board.text());
                continue;
            }
            assertEquals(expected, result.presses().size(), board.text());
            if (expected > 0) planned++;
            long mask = board.boxes();
            for (var press : result.presses()) {
                assertTrue((mask & 1L << press.row() * 7 + press.col()) != 0);
                mask = press.apply(mask);
                assertEquals(Long.bitCount(board.boxes()), Long.bitCount(mask));
            }
            for (int cell : result.path()) assertEquals(0, mask & 1L << cell);
        }
        assertTrue(planned > 50, "only " + planned);
    }

    private record Place(long mask, int at) {}

    /** Presses to reach the far row, -1 for none. The player stands on 0 to 48, or 49 for the open strip in front. */
    private static int walk(long start, int limit) {
        var steps = new HashMap<Place, Integer>();
        var queue = new ArrayDeque<Place>();
        steps.put(new Place(start, 49), 0);
        queue.add(new Place(start, 49));
        while (!queue.isEmpty() && steps.size() < limit) {
            var place = queue.removeFirst();
            int presses = steps.get(place), at = place.at;
            if (at < 7) return presses;
            for (int side = at == 49 ? 0 : -1; side < (at == 49 ? 7 : 0); side++) {
                for (int[] d : at == 49 ? new int[][] {{-1, 0}} : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                    int r = (at == 49 ? 7 : at / 7) + d[0], c = (at == 49 ? side : at % 7) + d[1];
                    if (c < 0 || c > 6) continue;
                    if (r == 7) {
                        step(steps, queue, new Place(place.mask, 49), presses, false);
                        continue;
                    }
                    if ((place.mask & 1L << r * 7 + c) == 0) {
                        step(steps, queue, new Place(place.mask, r * 7 + c), presses, false);
                        continue;
                    }
                    int br = r + d[0], bc = c + d[1];
                    if (br < 0 || br > 6 || bc < 0 || bc > 6 || (place.mask & 1L << br * 7 + bc) != 0) continue;
                    step(steps, queue, new Place(place.mask ^ 1L << r * 7 + c ^ 1L << br * 7 + bc, at), presses + 1, true);
                }
            }
        }
        return -1;
    }

    private static void step(Map<Place, Integer> steps, ArrayDeque<Place> queue, Place next, int presses, boolean press) {
        if (steps.getOrDefault(next, Integer.MAX_VALUE) <= presses) return;
        steps.put(next, presses);
        if (press) queue.addLast(next);
        else queue.addFirst(next);
    }

    @Test
    void entryWallFirstOfTwoNecessaryPushes() {
        var board = BoulderScanTest.walls();
        var result = solve(board);
        assertEquals(List.of(new Press(4, 0, Push.FORWARD), new Press(1, 6, Push.FORWARD)), result.presses());
        for (int i = 0; i < 10; i++) assertEquals(result, solve(board));
    }
}
