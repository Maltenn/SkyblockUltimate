package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.everyday.CakeYears.decode;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import java.time.Instant;

class CakeBookTest {
    static final Instant START = SkyblockCalendar.startOf(531, new SkyblockDate(SkyblockDate.Season.LATE_WINTER, 29));
    private final CakeBook book = new CakeBook();

    @Test void places() {
        assertEquals(0, book.put("bag", decode("1-51")).size());
        book.put("inventory", CakeYears.EMPTY);
        assertEquals("300", book.put("inventory", decode("51,300")).encode());
        book.put("bag", decode("1-50"));
        assertEquals("1-51,300", book.owned().encode());
        book.put("backpack:1", decode("51-52"));
        book.put("backpack:1", CakeYears.EMPTY);
        assertEquals("52-53", book.missing(53).encode());
        book.put("chest", decode("52"));
        book.put("chest", decode("53"));
        assertEquals(0, book.missing(53).size());
    }

    @Test void staleAndRestored() {
        assertFalse(book.bagOutOfDate());
        book.bagBonus = 51;
        assertTrue(book.bagOutOfDate());
        book.put("bag", decode("1-50"));
        assertTrue(book.bagOutOfDate());
        book.put("bag", decode("1-51"));
        assertFalse(book.bagOutOfDate());
        book.put("ender:5", decode("90"));
        book.put("backpack:99", CakeYears.EMPTY);
        book.claimedYear = 531;
        book.remindedYear = 530;
        book.lastCallYear = 529;
        var labels = book.encode();
        var restored = CakeBook.decode(key -> Optional.ofNullable(labels.get(key)));
        assertEquals(labels, restored.encode());
        assertEquals(book.owned(), restored.owned());
        assertEquals("100", restored.put("backpack:99", decode("100")).encode());
    }

    @Test void rollover() {
        assertEquals(530, CakeBook.newest(START.minusNanos(1)));
        assertEquals(531, CakeBook.newest(START));
        assertEquals(531, CakeBook.newest(START.plusSeconds(3600)));
    }
}
