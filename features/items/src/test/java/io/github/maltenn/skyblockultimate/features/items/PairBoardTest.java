package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import static io.github.maltenn.skyblockultimate.features.items.CardKeyTest.item;

class PairBoardTest {
    final PairBoard board = new PairBoard(SuperpairsTier.UNKNOWN);

    static void show(PairBoard board, int clicks, String... names) {
        var items = new ArrayList<MenuItem>();
        items.add(item(51, "Remaining Clicks: " + clicks));
        items.add(item(0, "Border"));
        for (int i = 0; i < names.length; i++) {
            if (names[i] != null) items.add(item(10 + i, names[i], names[i].equals("+3") ? "Superpairs Powerup" : ""));
        }
        board.observe(new Menu("unknown", "Superpairs (New)", Optional.empty(), 54, items), board.sequence() + 1);
    }

    @Test void mismatchThenPartnerAndCollection() {
        show(board, 14, "?", "?", "?");
        assertEquals(3, board.unseen());
        assertEquals(14, board.clicksLeft().orElseThrow());
        show(board, 13, "Apple", "?", "?");
        show(board, 12, "Apple", "Pear", "?");
        assertEquals(11, board.open().slot());
        show(board, 12, "?", "?", "?");
        assertEquals(2, board.seenOnce());
        assertEquals("A", board.letter(10));
        show(board, 11, "?", "?", "Apple");
        assertEquals(10, board.matchReady().orElseThrow().slot());
        assertEquals(PairBoard.Phase.SECOND, board.phase());
        show(board, 10, "?", "?", "?");
        assertEquals(1, board.knownPairs());
        assertEquals(board.letter(10), board.letter(12));
        show(board, 9, "Apple", "?", "Apple");
        assertEquals(1, board.collected());
        show(board, 9, null, "?", null);
        assertEquals(1, board.collected());
        board.reset();
        assertEquals(0, board.unseen());
        assertTrue(board.cards().isEmpty());
    }

    @Test void instantPowerAndFreeze() {
        show(board, 2, "?", "?", "?");
        show(board, 1, "+3", "Next button is instantly rewarded", "?");
        assertEquals(PairBoard.Phase.INSTANT, board.phase());
        assertEquals("", board.letter(10));
        assertEquals(1, board.powerups());
        assertTrue(board.partner(10).isEmpty());
        show(board, 0, "+3", "Apple", "?");
        show(board, 0, "+3", "Apple", "Apple");
        assertEquals(2, board.cards().size());
        assertEquals(0, board.collected());
        assertEquals(1, board.unseen());
    }

    @Test void zeroCanConfirmAlreadySeenCardsButNeverLearnNewOnes() {
        show(board, 4, "?", "?", "?");
        show(board, 3, "Apple", "?", "?");
        show(board, 2, "?", "?", "?");
        show(board, 0, "?", "Apple", "?");
        show(board, 0, "Apple", "Apple", "Pear");
        assertEquals(1, board.collected());
        assertEquals(1, board.unseen());
        assertNull(board.card(12));
        assertTrue(board.matchReady().isEmpty());
    }

    @Test void overFreezesBeforeReadingRewardItems() {
        show(board, 3, "?", "?");
        board.observe(new Menu("unknown", "Experiment over", Optional.empty(), 54, List.of(item(10, "Apple"))), 2);
        show(board, 1, "Apple", "Apple");
        assertTrue(board.cards().isEmpty());
    }

    @Test void afterZ() {
        String[] cards = new String[28];
        Arrays.fill(cards, "?");
        show(board, 30, cards);
        Arrays.setAll(cards, n -> "Reward" + n);
        show(board, 2, cards);
        assertEquals("Z", board.letter(35));
        assertEquals("AA", board.letter(36));
    }
}
