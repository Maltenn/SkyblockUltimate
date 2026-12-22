package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RewardBookTest {
    @Test
    void independentItemsEchoAndPersonalTotals() {
        var book = new RewardBook();
        assertTrue(book.accept("A", true, 50, 0));
        assertTrue(book.accept("B", true, 0, 100));
        assertFalse(book.accept("A", true, 50, 1999));
        assertFalse(book.accept("A", false, 50, 2999));
        assertTrue(book.accept("A", false, 50, 3000));
        assertEquals("B", book.last());
        assertTrue(book.accept("A", true, 60, 3001));
        book.clearRecent();
        assertTrue(book.accept("A", true, 70, 3002));
        assertEquals(3, book.count("A"));
        assertEquals(4, book.total());
        assertEquals(180, book.coins());
    }
}
