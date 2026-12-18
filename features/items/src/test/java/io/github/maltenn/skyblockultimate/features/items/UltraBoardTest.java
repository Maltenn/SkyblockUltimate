package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.UltraFrame.Phase.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class UltraBoardTest {
    private final UltraBoard board = new UltraBoard();

    // Slots in number order, with -1 for a missing number.
    static UltraFrame frame(UltraFrame.Phase phase, int... slots) {
        var numbers = new TreeMap<Integer, Integer>();
        for (int i = 0; i < slots.length; i++) if (slots[i] >= 0) numbers.put(i + 1, slots[i]);
        return new UltraFrame(phase, numbers, false);
    }

    @Test void freshRoundsAndMixedSnapshots() {
        board.accept(frame(WATCH, 4));
        board.accept(frame(REPEAT));
        board.clicked(4);
        assertTrue(board.done());
        board.accept(frame(WATCH, 4));
        assertEquals(0, board.position());
        assertTrue(board.numbers().isEmpty());
        board.accept(frame(WATCH, 4, 7));
        board.accept(frame(WATCH, 8, 7));
        board.accept(frame(REPEAT));
        assertEquals(8, board.slot(1));
        board.accept(frame(WATCH, 8, 7));
        board.accept(frame(WATCH, -1, 7));
        assertTrue(board.numbers().isEmpty());
        board.accept(frame(WATCH, 5));
        board.accept(frame(WATCH, 5, 2, 1));
        board.accept(frame(WATCH, -1, 2));
        board.accept(frame(WATCH));
        board.accept(new UltraFrame(WATCH, frame(WATCH, 3).numbers(), true));
        board.accept(frame(NONE));
        assertEquals(WATCH, board.phase());
        board.accept(frame(REPEAT));
        assertEquals(Map.of(1, 5, 2, 2, 3, 1), board.numbers());
    }

    @Test void leftoversOnlyAndJoiningLate() {
        board.accept(frame(REPEAT));
        board.accept(frame(REPEAT, 8));
        assertFalse(board.complete());
        board.accept(frame(WATCH, 4, 5));
        board.accept(frame(REPEAT));
        board.accept(frame(WATCH, 4));
        board.accept(frame(REPEAT, 4, 5));
        assertFalse(board.complete());
        assertTrue(board.numbers().isEmpty());
        assertTrue(UltraMarks.marks(board, true, true, true, true).isEmpty());
    }

    @Test void lateUntilClick() {
        board.accept(frame(WATCH, 3));
        board.accept(frame(REPEAT, 3, 6));
        assertEquals(0, board.position());
        board.clicked(6);
        assertEquals(0, board.position());
        board.accept(frame(REPEAT, 3, 6, 8));
        assertEquals(2, board.round());
        board.clicked(3);
        board.accept(frame(REPEAT, 1, 2));
        assertEquals(6, board.slot(board.next()));
    }

    @Test void onlyRevealedPrefixHeals() {
        board.accept(frame(WATCH, 2, 3, 4));
        board.accept(frame(REPEAT, 2, 3, 4));
        assertEquals(0, board.position());
        board.accept(frame(REPEAT));
        board.accept(frame(REPEAT, -1, 3, 4));
        board.accept(frame(REPEAT, 5, 3));
        assertEquals(0, board.position());
        board.accept(frame(REPEAT, 2, 3));
        board.accept(frame(REPEAT, 2));
        assertEquals(2, board.position());
        board.accept(frame(NONE));
        assertEquals(3, board.next());
    }

    @Test void gapAndTwenty() {
        board.accept(frame(WATCH, 5, -1, 8));
        board.accept(frame(REPEAT));
        assertFalse(board.complete());
        assertEquals(0, board.next());
        int[] slots = java.util.stream.IntStream.range(10, 30).toArray();
        board.accept(frame(WATCH, slots));
        board.accept(frame(REPEAT));
        for (int slot : slots) board.clicked(slot);
        assertEquals(20, board.position());
        assertTrue(board.done());
    }
}
