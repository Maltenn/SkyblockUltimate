package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ProfileBookTest {
    @Test void switchesWithoutLeakingAndPrunesByLastUse() {
        var book = new ProfileBook("", 2);
        var main = ProfilePagesTest.sample("Apple");
        book.update(main);
        book.select("alpha-Apple", "Apple", main);
        assertTrue(book.current().rows().isEmpty());
        assertEquals(2, book.profiles().size());
        assertEquals(List.of("Apple", "alpha-Apple"), ProfileCommand.names(book.save()));
        book.select("Apple", "Apple", main);
        book.select("Banana", "Banana", main);
        assertTrue(book.current().skills().isEmpty());
        assertTrue(book.own("alpha-Apple").isEmpty());
        assertFalse(book.own("Apple").orElseThrow().skills().isEmpty());
        var loaded = new ProfileBook(book.save(), 1);
        assertEquals("Banana", loaded.profiles().getFirst().key());
    }

    @Test void aChangeCountsWhoeverAsksFirst() {
        var next = new int[1];
        for (int ask = 0; ask < 5; ask++) {
            var book = new ProfileBook("", 3);
            book.update(ProfileSheet.empty("Apple", "Apple"));
            book.changed(old -> {
                next[0]++;
                assertEquals("Apple", old.key());
                return ProfilePagesTest.sample("Apple");
            });
            switch (ask) {
                case 0 -> assertFalse(book.current().rows().isEmpty());
                case 1 -> assertFalse(book.profiles().getFirst().rows().isEmpty());
                case 2 -> assertFalse(book.own("Apple").orElseThrow().rows().isEmpty());
                case 3 -> assertFalse(new ProfileBook(book.save(), 3).own("Apple").orElseThrow().rows().isEmpty());
                default -> {
                    book.select("Banana", "Banana", ProfileSheet.empty("", ""));
                    assertFalse(book.own("Apple").orElseThrow().rows().isEmpty());
                    assertTrue(book.current().rows().isEmpty());
                }
            }
            book.current();
            assertEquals(ask + 1, next[0], "made once");
        }
    }
}
