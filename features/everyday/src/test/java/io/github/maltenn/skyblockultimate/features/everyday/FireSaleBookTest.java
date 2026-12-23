package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.FireSaleReadTest.read;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class FireSaleBookTest {
    private final FireSaleBook book = new FireSaleBook();

    @Test
    void coarseClockAgesWithoutAnotherObservation() {
        assertFalse(book.record(read(1, "Starts in: 45h"), 0));
        assertEquals("in ~44h", book.countdown(3601));
        assertFalse(book.happening(161999, 60));
        assertEquals("", book.countdown(162000));
        assertFalse(book.happening(162000, 60));
        assertNotNull(book.current(165599));
        assertNull(book.current(165600));
        assertFalse(book.record(read(1, "Hat: 1/2"), 165601));
    }

    @Test
    void onlyStockConfirmsStartAndExpiresSixHoursLater() {
        book.record(read(1, "Starts in: 12m 30s"), 0);
        assertEquals("in 12m 30s", book.countdown(0));
        assertTrue(book.happening(150, 10));
        assertFalse(book.happening(150, 0));
        assertTrue(book.record(read(1, "Hat: /3k"), 750));
        assertFalse(book.record(read(1, "Hat: 1/3k"), 751));
        assertTrue(book.happening(869, 0));
        assertFalse(book.happening(870, 10));
        assertNotNull(book.current(751 + 21599));
        assertNull(book.current(751 + 21600));
    }

    @Test
    void unreadLineBeforeTheStockKeepsTheStart() {
        assertFalse(book.record(read(1, "Starts in: 5s"), 0));
        assertFalse(book.record(read(1, "Starting soon"), 5));
        assertFalse(book.record(read(1), 6));
        assertTrue(book.record(read(1, "Hat: 5/3k"), 10));
        assertFalse(book.record(read(1, "Hat: 4/3k"), 11));
        assertFalse(book.record(read(1), 12));
        assertFalse(book.record(read(1, "Hat: 3/3k"), 13));
    }

    @Test
    void stockMayComeSomeSecondsAfterZero() {
        assertFalse(book.record(read(1, "Starts in: 5s"), 0));
        assertNotNull(book.current(20));
        assertFalse(book.happening(20, 60));
        assertTrue(book.record(read(1, "Hat: 5/3k"), 20));
    }
}
