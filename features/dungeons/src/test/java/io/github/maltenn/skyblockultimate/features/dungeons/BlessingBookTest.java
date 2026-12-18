package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BlessingBookTest {
    private final BlessingBook book = new BlessingBook();
    private final List<String> five = List.of("Blessing of Power V");

    @Test
    void chatThenTab() {
        assertTrue(book.poll(five, 0).gains().isEmpty());
        assertEquals(10, book.found("Power", 5, "You", "found", 1).orElseThrow().total());
        assertTrue(book.estimated());
        assertTrue(book.poll(List.of("Blessing of Power X"), 100).gains().isEmpty());
        assertFalse(book.estimated());
        assertEquals(10, book.levels().get("Power"));
    }

    @Test
    void tabThenChat() {
        book.poll(BlessingPatterns.NONE.examples(), 0);
        assertEquals(new BlessingBook.Gain("Power", 5, 5, "", "tab"), book.poll(five, 10).gains().getFirst());
        assertTrue(book.found("Power", 5, "You", "found", 2010).isEmpty());
        assertEquals("You", book.last().player());
        assertFalse(book.estimated());
        assertTrue(book.found("Power", 5, "You", "found", 2100).isPresent());
    }

    @Test
    void pairDifferentMessagesOnlyOnce() {
        book.found("Power", 5, "", "picked", 0);
        assertTrue(book.found("Power", 5, "Player1", "found", 1500).isEmpty());
        assertEquals("Player1", book.last().player());
        assertTrue(book.found("Power", 5, "Player1", "found", 1500).isPresent());
        book.poll(List.of(), 10000);
        assertEquals(10, book.levels().get("Power"));
        assertTrue(book.estimated());
    }

    @Test
    void unconfirmedGainsExpireIndividually() {
        book.poll(five, 0);
        book.found("Power", 5, "", "picked", 1);
        book.found("Power", 5, "", "picked", 2);
        book.poll(five, 5001);
        assertEquals(10, book.levels().get("Power"));
        book.poll(five, 5002);
        assertEquals(5, book.levels().get("Power"));
        assertFalse(book.estimated());
    }

    @Test
    void staleAndMissingFooters() {
        book.poll(five, 0);
        book.reset();
        book.poll(five, 1);
        assertFalse(book.seen());
        book.poll(List.of(), 2);
        assertTrue(book.poll(five, 3).gains().isEmpty());
        book.poll(List.of(), 4);
        assertEquals(5, book.levels().get("Power"));
        book.poll(BlessingPatterns.NONE.examples(), 5);
        assertTrue(book.levels().isEmpty());
    }
}
