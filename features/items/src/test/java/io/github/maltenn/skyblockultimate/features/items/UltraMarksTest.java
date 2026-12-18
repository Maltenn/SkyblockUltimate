package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.UltraFrame.Phase.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.items.UltraBoardTest.frame;

class UltraMarksTest {
    @Test void independentSwitchesAndRemainingNumbers() {
        var board = new UltraBoard();
        board.accept(frame(WATCH, 8, 5, 4));
        assertTrue(UltraMarks.marks(board, true, true, true, true).isEmpty());
        board.accept(frame(REPEAT));
        var all = UltraMarks.marks(board, true, true, true, true);
        assertEquals(3, all.size());
        assertEquals(0x603adf86, all.get(8).highlight().orElseThrow());
        assertEquals(0x283adf86, all.get(5).highlight().orElseThrow());
        assertEquals("3", all.get(4).text().orElseThrow());
        assertEquals(0xffffff, all.get(4).textRgb());
        assertTrue(all.get(4).highlight().isEmpty());
        var tint = UltraMarks.marks(board, false, true, false, true);
        assertEquals(Set.of(8), tint.keySet());
        assertTrue(tint.get(8).text().isEmpty());
        assertTrue(UltraMarks.marks(board, false, false, true, true).isEmpty());
        board.clicked(8);
        var plain = UltraMarks.marks(board, true, false, true, true);
        assertEquals(Set.of(4, 5), plain.keySet());
        assertTrue(plain.get(5).highlight().isEmpty());
        var frozen = UltraMarks.marks(board, true, true, true, false);
        assertEquals(3, frozen.size());
        assertTrue(frozen.values().stream().allMatch(mark -> mark.highlight().isEmpty()));
        board.accept(frame(WATCH, 9, -1, 3));
        board.accept(frame(REPEAT));
        var partial = UltraMarks.marks(board, true, true, true, true);
        assertEquals(2, partial.size());
        assertTrue(partial.values().stream().allMatch(mark -> mark.highlight().isEmpty()));
    }
}
