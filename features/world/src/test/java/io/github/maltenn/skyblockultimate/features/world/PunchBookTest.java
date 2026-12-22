package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PunchBookTest {
    @Test
    void oneCreditPerName() {
        var book = new PunchBook();
        assertEquals(20, book.max());
        assertTrue(book.punched("Bob", 25, 1));
        assertFalse(book.punched("BOB", 25, 2));
        assertTrue(book.punched("Sue", 12, 3));
        book.repeat();
        assertEquals(1, book.repeats());
        assertEquals(2, book.count());
        assertEquals(37, book.seconds());
        assertFalse(book.full());
        assertEquals(List.of("amy", "Zed"), book.leftHere(List.of("Zed", "bob", "ME", "amy", "Amy"), "me"));
        book.limit(15);
        assertEquals(15, book.max());
        assertEquals(15, book.count());
        assertTrue(book.full());
        assertEquals(37, book.seconds());
    }
}
