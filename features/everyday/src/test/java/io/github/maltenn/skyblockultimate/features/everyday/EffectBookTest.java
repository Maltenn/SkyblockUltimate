package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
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

    /** The tab footer says "4 days" from 4 days and 23 hours down to 4 days. */
    @Test
    void wholeDaysInTheFooterKeepTheExactTime() {
        long day = 86400;
        book.set(EffectBook.GOD, 5 * day - 3600, "chat", 0);
        book.set(EffectBook.GOD, 4 * day, "tab", 120_000);
        assertEquals(5 * day - 3600 - 120, book.active(120_000).getFirst().seconds());
        book.add(EffectBook.GOD, day, 120_000);
        assertEquals(6 * day - 3600 - 120, book.active(120_000).getFirst().seconds());
        book.set(EffectBook.GOD, 2 * day, "tab", 300_000);
        assertEquals(2 * day, book.active(300_000).getFirst().seconds(), "a time that no longer fits is replaced");
        book.set(EffectBook.GOD, 2 * day, "tab", 900_000);
        assertEquals(2 * day, book.active(900_000).getFirst().seconds(), "never less than the footer says");
        book.set(EffectBook.GOD, day, "tab", 901_000);
        assertEquals(2 * day - 1, book.active(901_000).getFirst().seconds(), "the day just changed");
    }

    @Test
    void bundleAndSuspensionAcrossRestart() {
        book.set("Speed", 240, "menu", 0);
        book.set("God Potion", 100, "menu", 0);
        book.set("Hot Chocolate", 300, "menu", 0);
        book.set("Future Buff", 400, "menu", 0);
        assertEquals(3, book.active(0).size());
        assertEquals("god", EffectBook.group("Speed"));
        assertEquals("god", EffectBook.group("Pet Growth"), "Pet Luck until patch 0.28");
        assertEquals("mixin", EffectBook.group("Hot Chocolate"));
        assertEquals("other", EffectBook.group("Future Buff"));
        EffectBook restored = new EffectBook();
        restored.load(book.save(), 150000);
        assertEquals(1, restored.active(150000).size());
        restored.set("God Potion", 600, "chat", 160000);
        assertEquals(200, restored.active(160000).getFirst().seconds());
    }

    @Test
    void correctionsAndRestoredGrace() {
        String duck = EffectBook.MOBY_DUCK;
        book.sync(duck, 60, 0);
        assertFalse(book.warned(duck));
        assertEquals(1, book.tick(0).size());
        book.sync(duck, 5, 1000);
        assertTrue(book.warned(duck));
        assertTrue(book.tick(6000).isEmpty());
        book.load(book.save(), 305999);
        assertEquals(0, book.active(305999).getFirst().seconds());
        assertTrue(book.tick(306000).getFirst().ended());
        assertTrue(book.active(306000).isEmpty());
    }

    @Test
    void saltNamesAndSourceSurviveRestore() {
        String bonbon = "Lushlilac Bonbon";
        book.salts(Map.of(bonbon, 900L), 0);
        assertEquals(bonbon, book.match("Lushlilac"));
        assertTrue(book.match("Lush") == null);
        assertTrue(book.match("Prime Lushlilac") == null);
        book.salts(Map.of(bonbon, 900L, "Lushlilac", 300L, "Prime Lushlilac Bonbon", 800L), 0);
        assertEquals("Lushlilac", book.match("Lushlilac"));
        assertEquals("Prime Lushlilac Bonbon", book.match("Prime Lushlilac"));
        book.set("A", 900, "chat", 0);
        book.set("B", 900, "menu", 0);
        book.set("C", 900, "tab", 0);
        book.load(book.save(), 0);
        book.salts(Map.of("Lushlilac", 250L, "Prime Lushlilac Bonbon", 800L), 0);
        assertEquals(5, book.active(0).size());
        assertEquals(250, book.active(0).getFirst().seconds());
        assertEquals(java.util.List.of(new EffectBook.Change(new EffectBook.Effect(bonbon, 0, "other"), true, false)),
                book.tick(0));
    }
}
