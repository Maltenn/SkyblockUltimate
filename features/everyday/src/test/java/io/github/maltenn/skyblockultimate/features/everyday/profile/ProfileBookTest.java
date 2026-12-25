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

    @Test void aNameAloneIsListedWhenAProfileHasIt() {
        String id = "00000000-0000-0000-0000-000000000001";
        var book = new ProfileBook("", 3);
        assertFalse(book.lists("Apple", "Apple"));
        book.update(ProfileSheet.empty(id, "Apple"));
        assertTrue(book.lists(id, "Apple"));
        assertTrue(book.lists("Apple", "Apple"));
        assertFalse(book.lists("alpha-Apple", "Apple"));
        assertFalse(book.lists("00000000-0000-0000-0000-000000000002", "Apple"));
    }
}
