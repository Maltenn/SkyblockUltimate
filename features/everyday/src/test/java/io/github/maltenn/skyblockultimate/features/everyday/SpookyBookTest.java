package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import org.junit.jupiter.api.Test;

class SpookyBookTest {
    private final SpookyBook book = new SpookyBook();
    private final long start = SkyblockCalendar.startOfDay(255L * 372 + 88).toEpochMilli();

    @Test
    void repeatsAndWindow() {
        assertEquals(-1, book.since(start));
        assertFalse(book.up(start, 30));
        assertTrue(book.chest("trick", start));
        assertTrue(book.chest("party", start + 1000));
        assertFalse(book.chest("trick", start + 1999));
        assertTrue(book.chest("trick", start + 2000));
        assertTrue(book.up(start + 31999, 30));
        assertFalse(book.up(start + 32000, 30));
        assertEquals(30, book.since(start + 32000));
    }

    @Test
    void sourcePriority() {
        long festival = SkyblockEvent.SPOOKY_FESTIVAL.current(SkyblockCalendar.startOfDay(255L * 372 + 88))
                .start().toEpochMilli();
        assertEquals(3600, book.refresh(festival));
        book.sidebar(500, festival);
        assertEquals(498, book.refresh(festival + 2000));
        book.sidebar(490, festival + 3000);
        assertEquals(489, book.refresh(festival + 4000));
        book.sidebar(0, festival + 5000);
        assertEquals(3595, book.refresh(festival + 5000));
    }

    @Test
    void onlyFestivalTimeCounts() {
        assertEquals(-1, book.refresh(start));
        assertFalse(book.active(start));
        book.chest("party", start);
        assertEquals(-1, book.refresh(start));
        assertTrue(book.active(start + 299999));
        assertFalse(book.active(start + 300000));
        assertEquals(-1, book.average(1));
        book.chest("trick", start + 400000);
        book.refresh(start + 400000);
        assertEquals(150, book.average(2));
    }

    @Test
    void missingAndFallingPoints() {
        for (long[] sample : new long[][] {{12, 0}, {27, 15}, {22, 0}, {23, 1}}) {
            book.read(new SpookyPatterns.Candy(0, 0, sample[0]));
            assertEquals(sample[1], book.gained());
            book.read(null);
            assertEquals(-1, book.gained());
        }
    }
}
