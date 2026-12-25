package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.CooldownBook.Source.MANA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class CooldownBookTest {
    private final CooldownBook book = new CooldownBook();

    @Test
    void orderedAndExpiresOnce() {
        var a = book.start("A", "wand", 10, 0, MANA);
        var b = book.start("B", "rod", 3, 1000, MANA);
        assertNull(book.start("A", "wand", 10, 2000, MANA));
        assertEquals(List.of(b, a), book.active(2000));
        assertEquals(2000, book.active(2000).getFirst().readyMillis() - 2000);
        assertEquals(List.of(b), book.expire(4000));
        assertEquals(List.of(), book.expire(4001));
        assertEquals(8000, book.correct("A", 3, 5000).readyMillis());
        assertEquals(6000, book.correct("C", 1, 5000).readyMillis());
    }

    @Test
    void learnsOnlyBeyondTenPercentAndSeparatesDungeonCycles() {
        book.dungeon(true);
        book.start("A", "wand", 10, 0, MANA);
        book.correct("A", 6, 1000);
        book.start("B", "rod", 10, 0, MANA);
        book.correct("B", 8, 1000);
        var restored = new CooldownBook();
        restored.load(book.encode());
        restored.dungeon(true);
        assertEquals(17000, restored.start("A", "wand", 10, 10000, MANA).readyMillis());
        assertEquals(20000, restored.start("B", "rod", 10, 10000, MANA).readyMillis());
        restored.dungeon(false);
        assertEquals(30000, restored.start("A", "wand", 10, 20000, MANA).readyMillis());
        restored.forget();
        assertEquals("", restored.encode());
    }

    @Test
    void aMageWaitsLessFromTheFirstCastOn() {
        book.mage(45);
        assertEquals(10000, book.start("A", "wand", 10, 0, MANA).readyMillis(), "only in a dungeon");
        book.expire(10000);
        book.dungeon(true);
        assertEquals(25500, book.start("A", "wand", 10, 20000, MANA).readyMillis());
        assertEquals(30000, book.start("Soulcry", "katana", 10, 20000, MANA, false).readyMillis());
        book.correct("A", 5, 20500);
        assertEquals("", book.encode(), "as expected, nothing to learn");
        book.correct("A", 3, 20500);
        assertEquals("mage/A=3.5", book.encode());
        book.expire(40000);
        book.mage(0);
        assertEquals(50000, book.start("A", "wand", 10, 40000, MANA).readyMillis());
    }

    @Test
    void confirmedEarlyReuseCanLearnButClickCannotRestart() {
        book.start("A", "wand", 2, 0, MANA);
        assertNull(book.start("A", "wand", 2, 1600, CooldownBook.Source.CLICK));
        assertEquals(3200, book.start("A", "wand", 2, 1600, MANA).readyMillis());
    }
}
