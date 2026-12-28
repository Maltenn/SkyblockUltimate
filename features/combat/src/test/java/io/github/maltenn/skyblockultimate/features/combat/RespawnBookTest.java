package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonBoss.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RespawnBookTest {
    private final RespawnBook book = new RespawnBook(150);

    @Test
    void rangeAndLearningSwitch() {
        assertFalse(book.record(ASHFANG, 29));
        assertFalse(book.record(ASHFANG, 901));
        book.record(ASHFANG, 118);
        book.record(ASHFANG, 120);
        assertEquals(150, book.min(ASHFANG));
        assertEquals(150, book.max(ASHFANG));
        book.record(ASHFANG, 121);
        assertTrue(book.learned(ASHFANG));
        assertEquals(113, book.min(ASHFANG));
        assertEquals(126, book.max(ASHFANG));
        assertFalse(book.learned(BLADESOUL));
        book.start(BLADESOUL, 300);
        assertEquals(300, book.min(BLADESOUL));
        assertEquals(300, book.max(BLADESOUL));
        assertEquals(126, book.max(ASHFANG));
        book.start(BLADESOUL, 0);
        assertEquals(150, book.max(BLADESOUL));
        book.configure(180, false);
        assertFalse(book.record(ASHFANG, 300));
        assertFalse(book.learned(ASHFANG));
        assertEquals(180, book.max(ASHFANG));
        assertEquals("118,120,121", book.encode(ASHFANG));
    }

    @Test
    void boundedHistoryAndRecovery() {
        assertTrue(book.record(ASHFANG, 900));
        for (int i = 30; i < 40; i++) assertTrue(book.record(ASHFANG, i));
        String text = book.encode(ASHFANG);
        assertEquals("30,31,32,33,34,35,36,37,38,39", text);
        book.decode(BLADESOUL, text);
        assertEquals(text, book.encode(BLADESOUL));
        assertEquals(44, book.max(BLADESOUL));
        for (String invalid : new String[]{"120,wrong", "120,", "120,901", "20"}) {
            book.decode(BLADESOUL, invalid);
            assertEquals("", book.encode(BLADESOUL));
        }
    }
}
