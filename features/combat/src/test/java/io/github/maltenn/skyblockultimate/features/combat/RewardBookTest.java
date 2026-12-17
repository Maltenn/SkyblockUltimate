package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RewardBookTest {
    @Test
    void edgesAndExactCounts() {
        var book = new RewardBook();
        assertFalse(book.levelUp(WOLF).changed());
        assertTrue(book.hint(WOLF).opened());
        assertFalse(book.hint(WOLF).changed());
        assertFalse(book.menu(WOLF, 3).opened());
        assertFalse(book.hint(WOLF).changed());
        assertFalse(book.levelUp(WOLF).cleared());
        assertEquals(2, book.get(WOLF).count());
        assertTrue(book.menu(ZOMBIE, 1).opened());
        assertEquals(List.of(ZOMBIE, WOLF), book.lines());
        assertEquals(2, book.pending());
        assertTrue(book.menu(WOLF, 0).cleared());
        assertFalse(book.menu(WOLF, 0).cleared());
        assertTrue(book.levelUp(ZOMBIE).cleared());
        assertEquals(0, book.pending());
    }

    @Test
    void labelsAndLateIdentification() {
        var book = new RewardBook();
        book.hint(WOLF);
        book.menu(ZOMBIE, 3);
        for (var line : SlayerLevels.values()) {
            assertEquals(book.get(line), RewardBook.Entry.parse(book.get(line).format()));
        }
        for (String bad : List.of("", "menu:-1", "menu:99999999999999", "chat:4", "other:1")) {
            assertEquals(0, RewardBook.Entry.parse(bad).count());
        }
        book.merge(WOLF, "menu:3", 1);
        assertEquals(2, book.get(WOLF).count());
    }
}
