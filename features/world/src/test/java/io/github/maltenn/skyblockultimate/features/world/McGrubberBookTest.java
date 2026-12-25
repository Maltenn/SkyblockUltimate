package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
class McGrubberBookTest {
    private final McGrubberBook book = new McGrubberBook();

    @Test
    void priorityAndRemainder() {
        assertFalse(book.motes(12.5));
        assertTrue(book.motes(14.8));
        assertEquals(3, book.stacks());
        assertTrue(book.chat(4));
        assertFalse(book.motes(5));
        assertTrue(book.menu(60));
        assertFalse(book.chat(5));
        assertEquals(3, book.stacks());
        assertEquals(36, book.riftSecondsGained());
        assertEquals(24, book.riftSecondsLeft());
        assertEquals(15, book.motesPercent());
        book.menu(100);
        assertEquals(5, book.stacks());
        book.menu(50);
        assertEquals(2, book.stacks());
        assertTrue(book.hint().contains("50%"));
        book.menu(140);
        assertEquals(5, book.stacks());
        book.menu(-20);
        assertEquals(0, book.stacks());
    }

    @Test
    void anOrbTellsTheCountUntilSomethingBetterDoes() {
        assertFalse(book.orb(10));
        assertFalse(book.orb(28.5));
        assertFalse(book.orb(60));
        assertFalse(book.orb(265));
        assertEquals(-1, book.stacks());
        for (int burgers = 0; burgers <= 5; burgers++) {
            assertTrue(book.orb(25 + 40 * burgers));
            assertEquals(burgers, book.stacks());
        }
        assertEquals("Read from an orb", book.hint());
        assertEquals(5, McGrubberBook.restore(book.labels()).stacks());
        assertTrue(book.motes(10));
        assertFalse(book.orb(225));
        assertEquals(2, book.stacks());
    }

    @Test
    void seenOrbsWinOverTheFormula() {
        var other = McGrubberBook.restore(java.util.Map.of("orb_seen", "25@3,85@4,x@y,7"));
        assertTrue(other.orb(25));
        assertEquals(3, other.stacks());
        assertTrue(other.orb(85));
        assertEquals(4, other.stacks());
        assertFalse(other.orb(65), "the formula is wrong here, so it says nothing");
        var same = McGrubberBook.restore(java.util.Map.of("orb_seen", "25@0,65@1"));
        assertTrue(same.orb(105));
        assertEquals(2, same.stacks());
    }

    @Test
    void overrideAndDiagnostics() {
        book.menu(50);
        assertFalse(book.orb(10));
        for (int i = 25; i < 34; i++) book.orb(i);
        book.orb(26);
        book.override(0);
        assertFalse(book.menu(100));
        assertFalse(book.orb(25));
        assertEquals(0, book.stacks());
        var copy = McGrubberBook.restore(book.labels());
        assertEquals(2, copy.stacks());
        assertEquals(50, copy.percent());
        assertEquals(McGrubberBook.Source.MENU, copy.source());
        assertEquals("27@2,28@2,29@2,30@2,31@2,32@2,33@2,26@2", copy.labels().get("orb_seen"));
    }
}
