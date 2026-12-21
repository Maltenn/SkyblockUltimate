package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class DianaMagicBookTest {
    private final Instant now = Instant.ofEpochMilli(1750000000000L);
    private final int year = MythTerm.termYear(now);
    private final DianaMagicBook empty = DianaMagicBook.read("", year);

    @Test
    void simultaneousStacksAndShares() {
        var book = empty.add(now, 1, 3, 566, false).add(now, 2, 1, 483, false)
                .add(now, 3, 2, 999, true).add(now, 4, 1, -1, false)
                .add(now, 5, 1, 0, false).add(now, 6, 1, 100001, false);
        var s = book.term();
        assertEquals(s, book.profile());
        assertEquals(7, s.drops());
        assertEquals(2, s.shared());
        assertEquals(2, s.samples());
        assertEquals(566, s.best());
        assertEquals(483, s.last());
        assertEquals(1049, s.sum());
        assertEquals(524.5, s.average());
        assertEquals(2, s.sampleOrder());
        assertEquals(now.toEpochMilli(), s.history().getLast().millis());
        assertEquals(book, DianaMagicBook.read(book.label(), year));
    }

    @Test
    void rollingHistory() {
        var book = empty;
        for (int i = 1; i <= 12; i++) {
            book = book.add(now.plusMillis(i), i, 1, i * 10, false);
            if (i == 5) assertNull(book.term().trend());
            if (i == 6) assertEquals(30L, book.term().trend());
        }
        assertEquals(10, book.term().history().size());
        assertEquals(30, book.term().history().getFirst().value());
        assertEquals(65, book.term().average());
        assertEquals(book, DianaMagicBook.read(book.label(), year));
        assertEquals(99999.9, DianaMagicBook.mean(99999900000000L, 1000000000L));
    }

    @Test
    void rolloverOnReadOrWriteAndBackwardsClock() {
        var first = empty.add(now, 1, 1, 100000, false);
        var next = now.plus(124, ChronoUnit.HOURS);
        var read = DianaMagicBook.read(first.label(), year + 1);
        assertEquals(empty.term(), read.term());
        assertEquals(first.profile(), read.profile());
        var book = first.add(next, 2, 1, 500, false).add(now, 3, 1, 400, false);
        assertEquals(year + 1, book.year());
        assertEquals(2, book.term().samples());
        assertEquals(500, book.term().best());
        assertEquals(3, book.profile().samples());
        assertEquals(100000, book.profile().best());
        assertEquals(book, DianaMagicBook.read(book.label(), year));
    }

    @Test
    void rejectsDamagedLabels() {
        String good = empty.add(now, 1, 1, 566, false).label();
        for (String bad : new String[]{null, "", "2" + good, "1;0;a;b", "1;bad;0;0",
                good + ",", good.replace("566", "0"), good.replace("566", "100001"),
                good.replace("566", "99999999999999999999999"), "1".repeat(1025)})
            assertEquals(empty, DianaMagicBook.read(bad, year));
    }
}
