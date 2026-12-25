package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoColor.*;
import static io.github.maltenn.skyblockultimate.features.items.ChronoFrame.Phase.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ChronoMarksTest {
    @Test void duplicatesRunAndLookAhead() {
        var marks = new ChronoMarks();
        marks.index(ChronoFrameTest.item(1, "red_stained_glass", "Red", false), RED);
        marks.index(ChronoFrameTest.item(2, "red_terracotta", "Red", false), RED);
        marks.index(ChronoFrameTest.item(3, "blue_terracotta", "Blue", false), BLUE);
        var board = new ChronoBoard();
        var round = OptionalInt.of(3);
        for (var color : List.of(RED, RED, BLUE)) {
            board.accept(new ChronoFrame(WATCH, round, OptionalInt.empty(), Set.of(color)));
            board.accept(new ChronoFrame(WATCH, round, OptionalInt.empty(), Set.of()));
            assertTrue(marks.marks(board, true).isEmpty());
        }
        board.accept(new ChronoFrame(REPEAT, round, OptionalInt.empty(), Set.of()));
        var both = marks.marks(board, true);
        assertEquals("×2", both.get(1).text().orElseThrow());
        assertEquals(both.get(1), both.get(2));
        assertEquals(0x283adf86, both.get(3).highlight().orElseThrow());
        assertEquals(2, marks.marks(board, false).size());
        var late = new ChronoBoard();
        late.accept(new ChronoFrame(REPEAT, round, OptionalInt.empty(), Set.of(RED)));
        assertTrue(marks.marks(late, true).isEmpty());
        marks.index(ChronoFrameTest.item(4, "blue_terracotta", "Red", false), BLUE);
        assertTrue(marks.button("Red").isEmpty());
    }
}
