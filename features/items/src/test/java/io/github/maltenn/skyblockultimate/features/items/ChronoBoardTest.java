package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoColor.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoFrame.Phase.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ChronoBoardTest {
    private final ChronoBoard board = new ChronoBoard();

    private void frame(ChronoFrame.Phase phase, int round, ChronoColor... colors) {
        board.accept(new ChronoFrame(phase, OptionalInt.of(round), OptionalInt.empty(), Set.of(colors)));
    }

    private void replay(int round, ChronoColor... colors) {
        for (var color : colors) {
            frame(WATCH, round, color);
            frame(WATCH, round, color);
            frame(WATCH, round);
        }
        frame(REPEAT, round);
    }

    @Test void fullReplayAndRepeatedRun() {
        var sequence = List.of(RED, RED, BLUE, LIME);
        for (int i = 1; i <= 4; i++) {
            var prefix = sequence.subList(0, i);
            replay(i, prefix.toArray(ChronoColor[]::new));
            assertEquals(prefix, board.sequence());
            assertEquals(0, board.position());
            assertTrue(board.trusted());
            if (i >= 3) {
                assertEquals(2, board.nextRun());
                assertEquals(BLUE, board.after().orElseThrow());
            }
            board.clicked(PINK);
            assertEquals(0, board.position());
            prefix.forEach(board::clicked);
            assertTrue(board.done());
        }
    }

    @Test void acrossTimerAndLateUntilClick() {
        frame(WATCH, 2, RED);
        frame(REPEAT, 2, RED);
        assertEquals(List.of(RED), board.sequence());
        frame(REPEAT, 2, BLUE);
        assertTrue(board.trusted());
        replay(4, RED, BLUE, PINK);
        assertTrue(board.trusted());
        board.clicked(RED);
        frame(REPEAT, 4, LIME);
        assertEquals(List.of(RED, BLUE, PINK), board.sequence());
    }

    @Test void repairThenCorrectOldMistake() {
        replay(2, RED, BLUE);
        replay(3, BLUE, PINK);
        assertTrue(board.repaired());
        assertEquals(List.of(RED, BLUE, PINK), board.sequence());
        replay(4, LIME, BLUE, PINK, CYAN);
        assertFalse(board.repaired());
        assertTrue(board.trusted());
        assertEquals(LIME, board.next().orElseThrow());
    }

    @Test void ambiguousTailCannotRepair() {
        replay(2, RED, BLUE);
        frame(WATCH, 3, RED);
        frame(WATCH, 3, BLUE, PINK);
        frame(REPEAT, 3);
        assertFalse(board.trusted());
        assertTrue(board.next().isEmpty());
    }

    @Test void fullListWithoutFollowAndCappedRows() {
        var colors = new ChronoColor[25];
        Arrays.fill(colors, BLUE);
        colors[0] = RED;
        replay(25, colors);
        board.clicked(RED);
        var whole = ChronoCard.panel(board, SuperpairsTier.HIGH, 9, false, false).toString();
        var remaining = ChronoCard.panel(board, SuperpairsTier.HIGH, 9, false, true).toString();
        assertTrue(whole.contains(RED.iconId()));
        assertTrue(whole.contains("1 more"));
        assertFalse(remaining.contains(RED.iconId()));
        assertFalse(remaining.contains("1 more"));
        assertTrue(remaining.contains("Blue ×24"));
    }

    @Test void openedLate() {
        frame(REPEAT, 2, PINK);
        assertFalse(board.trusted());
        replay(3, RED, PINK, BLUE);
        assertTrue(board.trusted());
    }
}
