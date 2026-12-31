package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProfitBookTest {
    private final ProfitBook book = new ProfitBook();

    private void start() {
        book.questStarted("revenant_4", 0, 50_000, false, true);
    }

    @Test
    void purseBoundsFirstPaymentAndFallback() {
        for (long cost : new long[]{47_500, 52_500, 23_750, 26_250}) {
            start();
            book.fee(22_499, false, 1);
            book.fee(cost, false, 5000);
            book.fee(7000, true, 5000);
            assertEquals(-cost, book.questEnded(true, 6000, true).amount());
        }
        start();
        book.fee(50_000, false, 5001);
        assertEquals(-25_000, book.questEnded(false, 6100, true).amount());
        assertNull(book.questEnded(false, 6200, true));
        book.questStarted("sven_4", 7000, 50_000, false, false);
        assertEquals(-50_000, book.questEnded(false, 7100, false).amount());
    }

    /** Live capture 2026-12-31: 45,600 left the purse for a quest of 100,000, and we counted 50,000. */
    @Test
    void theDiscountIsLearnedAndUsedWhenThePaymentIsNotSeen() {
        book.questStarted("revenant_5", 0, 100_000, true, true);
        assertEquals(-50_000, book.questEnded(true, 1, true).amount());
        for (long paid : new long[]{45_600, 45_570}) {
            book.questStarted("revenant_5", 10, 100_000, true, true);
            book.fee(paid, false, 11);
            assertEquals(-paid, book.questEnded(true, 12, true).amount());
            book.questStarted("revenant_5", 20, 100_000, true, true);
            assertEquals(-45_600, book.questEnded(true, 21, true).amount());
        }
    }

    @Test
    void bankBeforeSidebarAndSpoof() {
        for (String example : SlayerProfit.BANK.examples()) {
            var m = SlayerProfit.BANK.compiled().matcher(example);
            assertTrue(m.matches());
            book.questStarted(0);
            book.fee(SlayerProfit.bankCoins(m.group("coins")), true, 1);
            book.shown("revenant_4", 2, 50_000, false, true);
            assertEquals(example.contains("1.9k") ? -1900 : -25000, book.questEnded(true, 3, true).amount());
            assertFalse(SlayerProfit.BANK.compiled().matcher("[VIP] Player: " + example).matches());
        }
    }

    @Test
    void partialStacksMatchOnceInEitherOrder() {
        start();
        book.chatDrop("New", 2, 10, 1, true);
        assertEquals(1, book.sackRow("New", 3, 10, 60001, true, false).count());
        assertEquals(0, book.chatDrop("New", 1, 10, 60002, true).count());
        book.chatDrop("New", 2, 10, 60003, true);
        assertEquals(2, book.sackRow("New", 2, 10, 120004, true, false).count());
        assertEquals(5, book.sackRow("Revenant Flesh", 5, 1, 120005, true, false).count());
    }

    @Test
    void sameFamilyReceiptsSurviveFirstTokenBatch() {
        start();
        book.chatDrop("Foul Flesh", 2, 10, 1, true);
        book.questEnded(true, 2, true);
        book.questStarted("revenant_5", 3, 100000, false, true);
        assertEquals("revenant_4", book.sackRow("Revenant Flesh", 20, 1, 4, true, false).key());
        book.close(5, 45000, true);
        assertEquals(0, book.sackRow("Foul Flesh", 2, 10, 6, true, false).count());
        assertEquals("revenant_5", book.sackRow("Revenant Flesh", 1, 1, 7, true, false).key());
        assertEquals(-49960, book.close(8, 45000, true).getFirst().net().amount());
    }

    @Test
    void delayedBatchSettlesOnceWithPreviousTierAndNet() {
        start();
        book.mob(100);
        book.chatDrop("Foul Flesh", 1, 5000, 100, true);
        book.questEnded(true, 10000, true);
        book.questStarted("sven_3", 11000, 20000, false, true);
        assertEquals("revenant_4", book.sackRow("Revenant Flesh", 50, 10, 12000, true, false).key());
        assertTrue(book.close(12000, 45000, true).isEmpty());
        assertEquals("sven_3", book.sackRow("Wolf Tooth", 30, 10, 13000, true, false).key());
        var result = book.close(13000, 45000, true).getFirst();
        assertEquals(-44400, result.net().amount());
        assertEquals(10, result.seconds());
        assertTrue(book.close(60000, 45000, false).isEmpty());
    }
}
