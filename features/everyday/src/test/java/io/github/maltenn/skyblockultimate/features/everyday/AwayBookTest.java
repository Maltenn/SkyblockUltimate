package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.AwayBook.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AwayBookTest {
    private final AwayBook book = new AwayBook();

    @Test void pausedTimeIsExcludedEvenAcrossRepeatedGreetings() {
        book.location(0, true, false);
        book.stop(20_000);
        book.location(21_000, false, false);
        book.stop(22_000);
        book.location(30_000, true, false);
        assertEquals(20, book.seconds(30_000));
        book.location(40_000, false, true);
        assertEquals(List.of(new Stay(LIMBO, 30, 1)), book.take());
        assertTrue(book.take().isEmpty());
        assertEquals(new Change(LIMBO, null), book.poll());
        assertEquals(new Change(LIMBO, book.last()), book.poll());
        assertNull(book.poll());
    }

    @Test void lateReentryStartsAgainAndDirectReturnUsesStopTime() {
        book.location(0, true, false);
        book.stop(5_000);
        book.location(15_001, true, false);
        book.stop(17_001);
        book.location(20_000, false, true);
        assertEquals(List.of(new Stay(LIMBO, 5, 1), new Stay(LIMBO, 2, 2)), book.take());
        assertNull(book.kind());
    }

    @Test void unconfirmedKickExpires() {
        book.message(0, true);
        book.message(14_000, true);
        book.location(15_000, false, false);
        book.location(16_000, false, true);
        assertNull(book.poll());
        assertTrue(book.take().isEmpty());
    }

    @Test void earlyKickHoldsOriginalTimeAndRemindsOnce() {
        book.message(0, true);
        assertNull(book.kind());
        book.message(5_000, true);
        book.location(14_999, false, false);
        book.message(27_000, false);
        assertFalse(book.retry(59_999));
        assertTrue(book.retry(60_000));
        book.stop(65_000);
        book.location(66_000, false, false);
        assertFalse(book.retry(70_000));
        book.location(1_799_999, false, true);
        assertEquals(List.of(new Stay(KICKED, 1799, 1)), book.take());
        assertNull(book.kind());
    }

    @Test void capIsSilentAndEndsOnce() {
        for (long end : List.of(1_800_000L, 1_801_000L)) {
            var timed = new AwayBook();
            timed.message(0, false);
            timed.location(end, false, false);
            assertNull(timed.kind());
            timed.location(end + 1, false, true);
            var stays = timed.take();
            assertEquals(List.of(new Stay(KICKED, 1800, 1)), stays);
            assertEquals("", line(stays, 0, 5));
        }
    }

    @Test void overlapKeepsBoth() {
        book.message(0, false);
        book.location(10_000, true, false);
        assertEquals(KICKED, book.kind());
        book.location(70_000, false, true);
        var stays = book.take();
        assertEquals(List.of(new Stay(LIMBO, 60, 1), new Stay(KICKED, 70, 1)), stays);
        assertEquals("Kicked out for 1m 10s", line(stays, 20, 30));
    }

    @Test void aggregateAndCompareIndividualRecords() {
        var stays = List.of(new Stay(LIMBO, 300, 2), new Stay(LIMBO, 424, 3));
        assertEquals("", line(stays, 0, 725));
        assertEquals("In Limbo 12m 4s · 3 times this session", line(stays, 424, 724));
        assertEquals("In Limbo 2h 5m · longest yet", line(List.of(new Stay(LIMBO, 7501, 2)), 50, 30));
        assertEquals("Kicked out for 1m 10s · 2 times this session",
                line(List.of(new Stay(KICKED, 25, 1), new Stay(KICKED, 45, 2)), 0, 30));
        assertEquals("5s", duration(5));
        assertEquals("1h", duration(3600));
        assertEquals(0, longest("broken"));
        assertEquals(0, longest("-8"));
        assertEquals(300, longest("300"));
    }
}
