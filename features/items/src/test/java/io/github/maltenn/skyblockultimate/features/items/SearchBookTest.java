package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchBookTest {
    @Test
    void storageAndHistory() {
        var book = new SearchBook(" Bow ;bow; ;", " a ; B; A;; " + "x".repeat(42));
        assertEquals(List.of("Bow"), book.saved());
        assertEquals(List.of("a", "B", "x".repeat(40)), book.recent());
        assertEquals(book, new SearchBook("Bow", book.formatRecent()));
        assertEquals(List.of("b", "a"), book.remember("b", 2).recent());
        assertEquals(book, book.remember("none", 0));
        assertEquals("a b", book.remember("a;b", 1).formatRecent());
    }

    @Test
    void shortcutsAndRanking() {
        var book = new SearchBook("Long bow;Bow deluxe;Bow A", "bow a;Bow B;1;2;3;4;5;6;7");
        assertEquals(9, book.numbered().size());
        assertEquals("Bow B", book.best("#4", List.of()).getFirst().text());
        assertEquals("Long bow", book.best("#1", List.of()).getFirst().text());
        assertEquals(List.of("Bow A", "Bow deluxe", "Bow B", "Bow"),
                book.best("BOW", List.of("Bow")).stream().map(SearchBook.Entry::text).toList());
        assertEquals("Bow", new SearchBook("Long bow", "").best("bow", List.of("Bow")).getFirst().text());
    }
}
