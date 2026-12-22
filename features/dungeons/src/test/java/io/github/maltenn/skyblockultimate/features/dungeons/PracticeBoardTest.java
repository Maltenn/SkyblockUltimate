package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PracticeBoardTest {
    @Test
    void followReaderPlan() {
        var random = new Random(21);
        for (var kind : PracticeKind.values()) {
            for (int i = 0; i < 30; i++) {
                var board = PracticeBoards.create(kind, random, 4);
                for (int t = 0; t < 300 && !board.solved(); t++) {
                    if (board.moves().isEmpty()) board.tick();
                    else {
                        var move = board.moves().entrySet().iterator().next();
                        assertEquals(PracticeBoard.Result.HIT, board.click(move.getKey(), move.getValue() < 0 ? 1 : 0));
                    }
                }
                assertTrue(board.solved(), kind.id());
                assertEquals(board.bestClicks(), board.clicks());
                assertEquals(0, board.misses());
            }
        }
    }

    @Test
    void wrongClicksAndReversibleSteps() {
        for (var kind : PracticeKind.values()) {
            if (kind == PracticeKind.MELODY) continue;
            var board = PracticeBoards.create(kind, new Random(12), 10);
            var before = board.items();
            int slot = before.stream().filter(i -> !i.name().isEmpty() && !board.moves().containsKey(i.slot()))
                    .findFirst().orElseThrow().slot();
            assertEquals(PracticeBoard.Result.MISS, board.click(slot, 0));
            assertEquals(1, board.misses());
            if (kind == PracticeKind.PANES || kind == PracticeKind.SAME_COLOR) {
                assertNotEquals(before, board.items());
                board.click(slot, 1);
            }
            assertEquals(before, board.items());
            assertEquals(PracticeBoard.Result.IGNORED, board.click(0, 0));
        }
    }

    @Test
    void naturallyShinyTargetCountsOnce() {
        var slots = PracticeBoards.empty(5);
        slots.set(10, PracticeBoards.item(10, "nether_star"));
        slots.set(11, PracticeBoards.item(11, "netherrack"));
        var board = new PracticeBoard(PracticeKind.STARTS_WITH, "What starts with: 'N'?", "N", slots, null);
        assertTrue(slots.get(10).glint());
        assertEquals(2, board.bestClicks());
        assertEquals(PracticeBoard.Result.HIT, board.click(10, 0));
        assertEquals(PracticeBoard.Result.MISS, board.click(10, 0));
        assertEquals(List.of(11), StartsWith.read(board.asMenu()).orElseThrow().targets());
    }
}
