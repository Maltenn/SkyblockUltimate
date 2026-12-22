package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class QueueBookTest {
    private final QueueBook book = new QueueBook();

    private long eta(long now) { return book.reading(now).etaMillis(); }

    @Test void steadyAndBatches() {
        for (int i = 0; i <= 70; i++) {
            book.seen(i * 1000L, 100 - i);
            if (i >= 20) assertEquals((100 - i) * 1000, eta(i * 1000L), (100 - i) * 100);
        }
        book.seen(80_000, 200);
        book.seen(110_000, 180);
        book.seen(140_000, 160);
        assertEquals(240_000, eta(140_000));
        assertEquals(225_000, eta(155_000));
    }

    @Test void slowTailReplacesFastStart() {
        book.seen(0, 300);
        book.seen(5_000, 200);
        book.seen(10_000, 100);
        for (int i = 1; i <= 6; i++) book.seen(10_000 + i * 60_000, 100 - i);
        assertEquals(1, book.reading(370_000).perMinute());
        for (int i = 1; i <= 40; i++) book.seen(370_000 + i * 1000, 94 - i);
        assertEquals(60, book.reading(410_000).perMinute());
    }

    @Test void slowQueueKeepsThreeSteps() {
        book.seen(0, 10);
        book.seen(110_000, 7);
        book.seen(220_000, 6);
        book.seen(330_000, 5);
        assertEquals(330_000, eta(330_000));
    }

    @Test void repeatsDoNotMoveTheClockOrCreateSteps() {
        book.seen(0, 40);
        book.seen(100_000, 40);
        assertNull(book.reading(100_000).etaMillis());
        book.seen(110_000, 39);
        book.seen(130_000, 39);
        assertNull(book.reading(130_000).etaMillis());
        book.update(249_999, false);
        assertTrue(book.running());
        assertNull(book.update(250_000, false));
        assertFalse(book.running());
        assertTrue(book.seen(250_001, 38));
    }

    @Test void readinessAndStallBoundary() {
        book.seen(0, 40);
        book.seen(10_000, 39);
        book.seen(19_999, 38);
        assertNull(book.reading(19_999).etaMillis());
        assertNotNull(book.reading(20_000).etaMillis());
        book.seen(30_000, 37);
        book.seen(50_000, 37);
        assertEquals(350_000, eta(50_000));
        assertTrue(eta(50_001) > eta(50_000));
        assertTrue(eta(60_000) > eta(50_001));
    }

    @Test void priorityAndResetPreserveWait() {
        book.seen(0, 20);
        book.seen(10_000, 16);
        book.seen(20_000, 18);
        assertEquals(180_000, eta(20_000));
        book.seen(30_000, 20);
        assertNull(book.reading(30_000).etaMillis());
        assertFalse(book.seen(40_000, 21));
        book.seen(50_000, 11);
        assertNull(book.reading(50_000).etaMillis());
        book.seen(60_000, 1);
        assertEquals(1000, eta(60_000));
        assertEquals(0, eta(62_000));
        assertEquals(new QueueBook.Arrival(20, 62_000), book.update(62_000, true));
        assertNull(book.update(62_001, true));
    }

    @Test void threeHourLimit() {
        book.seen(0, 1082);
        book.seen(10_000, 1081);
        book.seen(20_000, 1080);
        assertEquals(10_800_000, eta(20_000));
        assertNull(book.reading(41_000).etaMillis());
    }

    @Test void stopCannotReviveAnExpiredWaitBetweenTicks() {
        book.seen(0, 40);
        book.stop(120_000);
        book.restart(120_001);
        assertNull(book.update(120_002, true));
        assertFalse(book.running());
    }

    @Test void lobbyUsesStopEvenWhenTitleIsOld() {
        book.seen(0, 40);
        book.stop(119_999);
        book.restart(149_999);
        assertNull(book.update(154_998, false));
        assertEquals(new QueueBook.Arrival(40, 154_999), book.update(154_999, false));
        assertNull(book.update(155_000, true));
    }

    @Test void lateRestartIsQuiet() {
        book.seen(0, 40);
        book.stop(1000);
        book.restart(31_001);
        assertNull(book.update(36_001, false));
        assertNull(book.update(61_000, false));
        assertFalse(book.running());
        book.seen(70_000, 40);
        book.stop(71_000);
        book.restart(131_000);
        assertNull(book.update(131_000, true));
        assertTrue(book.seen(131_000, 39));
    }

    @Test void reconnectChecksBothTimeAndPlace() {
        book.seen(0, 40);
        book.stop(100_000);
        book.restart(159_998);
        assertFalse(book.seen(159_999, 50));
        assertEquals(159_999, book.reading(159_999).waitedMillis());
        book.stop(160_000);
        book.restart(160_001);
        assertTrue(book.seen(160_002, 61));
        book.stop(161_000);
        book.restart(220_999);
        assertTrue(book.seen(221_000, 60));
        assertEquals(0, book.reading(221_000).waitedMillis());
    }
}
