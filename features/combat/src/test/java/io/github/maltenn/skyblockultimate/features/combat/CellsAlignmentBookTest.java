package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CellsAlignmentBookTest {
    private final CellsAlignmentBook book = new CellsAlignmentBook();

    private CellsAlignmentBook.State read(long now) {
        return book.read(now, 6000, 10000, 1500);
    }

    @Test
    void overlapAndReplacement() {
        book.received("Ada", 0);
        book.received("Ben", 2000);
        book.received("ADA", 3000);
        var state = read(8000);
        assertEquals("ADA", state.by());
        assertEquals(1000, state.left());
        assertEquals(2, state.rows().size());
        assertEquals(new CellsAlignmentBook.Row("Ben", 0, 4, true), state.rows().getFirst());
        assertEquals(10, state.rows().getLast().tenths());
        assertEquals(0, read(9000).left());
        assertEquals(1, read(12000).rows().size());
        assertTrue(read(13000).rows().isEmpty());
    }

    @Test
    void outgoingPairsUseFirstTimeInEitherOrder() {
        for (boolean selfFirst : new boolean[]{true, false}) {
            for (int gap : new int[]{500, 501}) {
                book.clear();
                book.own(selfFirst ? -1 : 3, 0);
                assertEquals(selfFirst ? 6000 : 0, read(0).left());
                book.own(selfFirst ? 3 : -1, gap);
                var state = read(gap);
                assertEquals(1, state.rows().size());
                assertEquals(gap == 500 ? 5500 : selfFirst ? 0 : 6000, state.left());
                assertEquals(gap == 500 || selfFirst ? 3 : 0, state.others());
            }
        }
    }

    @Test
    void oldestDropsAndResetForgetsTime() {
        for (int i = 0; i <= 10; i++) book.received("P" + i, i);
        assertEquals(10, read(11).rows().size());
        assertTrue(read(11).rows().stream().noneMatch(r -> r.name().equals("P0")));
        book.clear();
        assertTrue(book.empty());
        book.received("New", 0);
        assertEquals(6000, read(0).left());
    }

    @Test
    void clockRollbackDoesNotRepeatWarningOrReviveTime() {
        book.received("Ada", 100);
        read(100);
        assertTrue(read(4600).warning());
        assertFalse(read(0).warning());
        assertEquals(1500, read(0).left());
        assertFalse(read(4700).warning());
        assertEquals(0, read(6200).left());
        assertEquals(0, read(100).left());
    }

    @Test
    void changingLimitCannotWarnTwice() {
        book.received("Ada", 0);
        read(0);
        assertTrue(read(4500).warning());
        assertFalse(book.read(4600, 6000, 10000, 500).warning());
        assertFalse(book.read(5500, 6000, 10000, 500).warning());
    }

    @Test
    void shortBuffNeverArms() {
        book.received("Ada", 0);
        assertFalse(book.read(0, 1000, 10000, 1500).warning());
        assertFalse(book.read(500, 1000, 10000, 1500).warning());
    }
}
