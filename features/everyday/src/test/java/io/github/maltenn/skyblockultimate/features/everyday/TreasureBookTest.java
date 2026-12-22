package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TreasureBookTest {
    private final TreasureBook book = new TreasureBook();

    @Test
    void independentWaitsAndExpiry() {
        book.find("first", "A", "A", null, 0);
        book.find("second", "B", "B", null, 1);
        assertNull(book.gain("C", "C", 10, 100));
        assertEquals("A", book.gain("C", "A", 3, 2000));
        assertNull(book.gain("A", "A", 7, 2000));
        assertNull(book.gain("B", "B", 9, 2002));
        assertTrue(book.expire(2002));
        assertEquals(3.0, book.entries.get("A").quantity(0, 0));
        var b = book.entries.get("B");
        assertEquals(1, b.missing());
        assertNull(b.quantity(0, 0));
        assertEquals(4.5, b.quantity(9, 2));
    }

    @Test
    void onlyRealSamplesTeach() {
        assertTrue(book.find("same", "A", "A", null, 0));
        assertFalse(book.find("same", "A", "A", null, 299));
        assertTrue(book.find("same", "A", "A", null, 301));
        var a = book.entries.get("A");
        assertEquals(1, a.missing());
        assertEquals("A", book.gain("A", "", 4, 400));
        assertEquals(8.0, a.quantity(0, 0));
        book.find("6x", "A", "A", 6L, 500);
        assertNull(book.gain("A", "", 12, 501));
        assertEquals(15.0, a.quantity(0, 0));
        assertEquals(14.0, a.quantity(2, 1));
        assertEquals(2, a.measured);
    }

    @Test
    void recipesAndVisibility() {
        book.proc(0);
        assertFalse(book.visible(1));
        book.find("first", "ICE", "Ice", 1L, 10);
        assertTrue(book.visible(10));
        book.proc(100);
        assertTrue(book.visible(300099));
        assertFalse(book.visible(300100));
        assertEquals(26090, TreasureBook.ice("ICE") + TreasureBook.ice("PACKED_ICE")
                + TreasureBook.ice("ENCHANTED_ICE") + TreasureBook.ice("ENCHANTED_PACKED_ICE")
                + TreasureBook.ice("ICE_BAIT") + book.compact * 160);
    }
}
