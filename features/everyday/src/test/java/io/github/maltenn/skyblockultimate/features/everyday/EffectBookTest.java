package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EffectBookTest {
    private final EffectBook book = new EffectBook();

    @Test
    void jumpRefreshRestoreAndEnd() {
        book.set("Pest Repellent", 70, "menu", 0);
        assertTrue(book.tick(0).isEmpty());
        var warning = book.tick(50000).getFirst();
        assertFalse(warning.ended());
        assertEquals(20, warning.effect().seconds());
        book.set("Pest Repellent", 19, "menu", 51000);
        assertTrue(book.tick(51000).isEmpty());
        EffectBook restored = new EffectBook();
        restored.load(book.save(), 60000);
        assertEquals(10, restored.active(60000).getFirst().seconds());
        assertTrue(restored.tick(60000).isEmpty());
        assertTrue(restored.tick(70000).getFirst().ended());
        assertTrue(restored.tick(71000).isEmpty());
    }

    @Test
    void exactThresholdAndNewDrink() {
        book.set("Agility", 61, "chat", 0);
        assertEquals(1, book.tick(1000).size());
        assertTrue(book.tick(2000).isEmpty());
        book.add("Agility", 10, 2000);
        assertTrue(book.tick(2000).isEmpty());
        assertEquals(1, book.tick(11000).size());
    }

    @Test
    void coarseReadCannotReplaceFreshOrCutExactTime() {
        for (String source : new String[]{"menu", "chat"}) {
            book.set("Spelunker", 500, source, 0);
            book.set("Spelunker", 480, "tab", 5000);
            assertEquals(495, book.active(5000).getFirst().seconds());
        }
        book.set("Spelunker", 500, "menu", 0);
        book.set("Spelunker", 120, "tab", 61000);
        assertEquals(439, book.active(61000).getFirst().seconds());
    }

    @Test
    void bundleAndSuspensionAcrossRestart() {
        book.set("Speed", 240, "menu", 0);
        book.set("God Potion", 100, "menu", 0);
        book.set("Hot Chocolate", 300, "menu", 0);
        book.set("Future Buff", 400, "menu", 0);
        assertEquals(3, book.active(0).size());
        assertEquals("god", EffectBook.group("Speed"));
        assertEquals("mixin", EffectBook.group("Hot Chocolate"));
        assertEquals("other", EffectBook.group("Future Buff"));
        EffectBook restored = new EffectBook();
        restored.load(book.save(), 150000);
        assertEquals(1, restored.active(150000).size());
        restored.set("God Potion", 600, "chat", 160000);
        assertEquals(200, restored.active(160000).getFirst().seconds());
    }
}
