package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GiftBookTest {
    private final GiftBook book = new GiftBook();

    @Test
    void recentSingleLossOnly() {
        assertFalse(book.lost("WHITE_GIFT", 1, 0));
        book.held("GOLD_GIFT", 0);
        assertFalse(book.lost("GOLD_GIFT", 1, 10));
        for (String id : GiftBook.IDS) {
            book.held(id, 0);
            book.held("", 1);
            assertFalse(book.lost(id, 2, 10));
            assertTrue(book.lost(id, 1, 2001));
            assertFalse(book.lost(id, 1, 2002));
        }
        assertEquals(4, book.uses);
    }

    @Test
    void newestRefundOnlyWithinWindow() {
        book.held("RED_GIFT", 0);
        book.lost("RED_GIFT", 1, 0);
        book.held("PARTY_GIFT", 1000);
        book.lost("PARTY_GIFT", 1, 1000);
        assertTrue(book.refund(121000));
        assertFalse(book.refund(121001));
        assertEquals(1L, book.used.get("RED_GIFT"));
        assertEquals(0L, book.used.get("PARTY_GIFT"));
    }

    @Test
    void interleavedRepeatsAndExpiry() {
        assertFalse(book.active(0));
        book.held("GREEN_GIFT", 1);
        assertTrue(book.active(1));
        book.held("", 2);
        var coins = GiftPatternsTest.parse("COMMON! +500 Coins");
        assertTrue(book.reward(coins, 10));
        book.reward(GiftPatternsTest.parse("RARE! +500 Combat XP"), 20);
        assertFalse(book.reward(coins, 509));
        assertTrue(book.reward(coins, 510));
        assertEquals(1000, book.coins);
        assertEquals(500L, book.skills.get("Combat"));
        assertEquals(2L, book.rarities.get("common"));
        assertEquals(1L, book.rarities.get("rare"));
        assertTrue(book.active(180509));
        assertFalse(book.active(180510));
    }
}
