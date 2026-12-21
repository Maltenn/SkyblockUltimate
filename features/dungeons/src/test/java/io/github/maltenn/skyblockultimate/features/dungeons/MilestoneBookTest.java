package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonClass.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MilestoneBookTest {
    @Test
    void reconnectAndReset() {
        var book = new MilestoneBook();
        book.fallback = HEALER;
        assertEquals(HEALER, book.playerClass());
        book.record(MAGE, "❷", "dealt", 300000, "07s", 7);
        assertEquals(2, book.step);
        assertEquals(MAGE, book.playerClass());
        book.record(MAGE, "②", "dealt", 300000, null, -1);
        book.record(TANK, "1", "tanked and dealt", 36000, null, -1);
        assertEquals(2, book.step);
        assertEquals(TANK, book.playerClass());
        book.record(TANK, "\uE012", "tanked and dealt", 720000, null, -1);
        assertTrue(book.counted);
        assertEquals(3, book.step);
        book.record(MAGE, "❸", "dealt", 1200000, "20s", 20);
        assertFalse(book.counted);
        book.damage = 10L;
        assertNull(book.share());
        book.teamDamage = 0L;
        assertNull(book.share());
        book.reset();
        assertEquals(0, book.step);
        assertNull(book.playerClass());
        assertNull(book.damage);
        assertNull(book.teamDamage);
        assertNull(book.amount);
    }
}
