package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
class LogbookBookTest {
    @Test void replaceAndSubtractOnlyWaitingEntries() {
        var book = new LogbookBook();
        var first = List.of(new LogbookRead.Entry(1, "Sam", 3, 0));
        book.add(new LogbookRead(2, 2, first));
        assertFalse(book.complete());
        assertEquals(1, book.totals(Set.of(), Set.of()).pagesRead());
        book.add(new LogbookRead(1, 2, List.of(new LogbookRead.Entry(1, "Duke", 4, 2))));
        assertTrue(book.complete());
        assertEquals(new LogbookBook.Totals(7, 2, 4, List.of("Sam"), 2, 2, 2, 1),
                book.totals(Set.of("Sam", "Other"), Set.of("Sam")));
        book.add(new LogbookRead(2, 2, List.of(new LogbookRead.Entry(1, "Sam", 4, 4))));
        assertEquals(6, book.totals(Set.of(), Set.of()).accepted());
        book.add(new LogbookRead(1, 1, List.of(new LogbookRead.Entry(1, "Sam", 4, 4))));
        assertTrue(book.complete());
        assertEquals(0, book.totals(Set.of("Sam"), Set.of()).open());
        book.add(new LogbookRead(1, 3, first));
        assertFalse(book.complete());
    }
}
