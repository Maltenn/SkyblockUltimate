package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import org.junit.jupiter.api.Test;

class GoldorBoardTest {
    private GoldorBoard board = new GoldorBoard(true);

    private GoldorBoard.Change line(Kind kind, int done, int size) {
        var change = board.progress(done % 2 == 0 ? "ME" : "Me", kind, done, size, "me");
        assertEquals(size - done, change.current().left());
        assertTrue(change.current().unknown() >= 0);
        return change;
    }

    @Test
    void fourSections() {
        int index = 0;
        for (int total : new int[]{7, 8, 7, 7}) {
            assertEquals(++index, board.section().number());
            assertEquals(total, board.section().total());
            for (int i = 1; i < total; i++) {
                assertEquals(i == total - 1, line(i <= 2 ? LEVER : TERMINAL, i, total).last());
            }
            var full = line(DEVICE, total, total);
            assertTrue(full.current().device());
            assertEquals(0, full.current().unknown());
            if (index < 4) {
                assertEquals("waiting_gate", board.section().state());
                assertEquals(total, board.destroy("me").mine());
            } else {
                assertEquals("none", board.section().gateState());
                assertEquals("done", board.section().state());
                assertNull(board.destroy("me"));
                assertNull(board.progress("Me", TERMINAL, 1, 7, "me"));
            }
        }
        assertEquals(29, board.mine("mE"));
        assertEquals(1, board.players("").size());
    }

    @Test
    void earlyAndMissedGate() {
        assertTrue(board.destroy("").early());
        assertNull(board.destroy(""));
        assertEquals("destroyed", board.section().gateState());
        assertEquals(1, line(TERMINAL, 7, 7).finished().number());
        assertEquals("closed", board.section().gateState());
        line(DEVICE, 8, 8);
        assertEquals(2, line(LEVER, 1, 7).finished().number());
        assertEquals(3, board.section().number());
        assertEquals(1, board.section().levers());
    }

    @Test
    void aheadOnlyFillsLaterGap() {
        line(TERMINAL, 1, 8);
        var before = board.section();
        assertTrue(line(DEVICE, 1, 8).early());
        assertEquals(before, board.section());
        assertEquals(1, board.players("").getFirst().early());
        line(LEVER, 8, 8);
        assertFalse(board.section().device());
        board.destroy("Me");
        line(TERMINAL, 2, 7);
        assertTrue(board.section().device());
        assertEquals(0, board.section().unknown());
    }

    @Test
    void firstDeviceAfterEarlyLine() {
        line(TERMINAL, 1, 8);
        line(DEVICE, 1, 8);
        line(LEVER, 8, 8);
        board.destroy("Me");
        var first = line(DEVICE, 1, 7);
        assertFalse(first.early());
        assertTrue(first.current().device());
        assertEquals(0, first.current().unknown());
    }

    @Test
    void firstDeviceIsCurrentAndEqualLeverAdvances() {
        line(LEVER, 1, 8);
        line(DEVICE, 1, 8);
        line(LEVER, 1, 7);
        assertEquals(3, board.section().number());
        assertFalse(board.section().device());
        line(TERMINAL, 7, 7);
        board.destroy("");
        assertFalse(line(DEVICE, 1, 7).early());
        assertTrue(board.section().device());
    }

    @Test
    void unknownAndCapped() {
        board = new GoldorBoard(false);
        line(LEVER, 3, 7);
        assertEquals(0, board.section().number());
        line(LEVER, 4, 7);
        line(LEVER, 5, 7);
        assertEquals(2, board.section().levers());
        assertEquals(3, board.section().unknown());
        assertEquals("unknown", line(TERMINAL, 6, 7).current().remaining());
        assertFalse(line(DEVICE, 6, 7).last());
        line(DEVICE, 2, 8);
        assertEquals(2, board.section().number());
        board = new GoldorBoard(false);
        assertEquals(0, board.tasks());
        assertEquals(2, line(TERMINAL, 2, 8).current().number());
    }
}
