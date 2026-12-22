package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;

class WardrobeBookTest {
    @Test void pagesAndPersistence() {
        var book = new WardrobeBook();
        read(book, page(1, 3));
        read(book, page(2, 3));
        assertEquals(18, book.known(ARMOR).size());
        assertTrue(book.known(ARMOR).stream().allMatch(s -> s.complete() && s.total() == 400));
        assertEquals(3, book.equipped(ARMOR).orElseThrow().number());
        read(book, page(1, 5));
        assertEquals(5, book.equipped(ARMOR).orElseThrow().number());
        assertEquals(9, book.known(ARMOR).stream().filter(s -> s.page() == 2).count());
        var menu = page(1, 1);
        book.read(EQUIPMENT, menu, contents(menu), 1, ignored -> OptionalDouble.empty());
        var restored = WardrobeBook.load(book.save());
        for (var kind : List.of(ARMOR, EQUIPMENT)) {
            assertEquals(List.copyOf(book.known(kind)), List.copyOf(restored.known(kind)));
        }
        assertTrue(WardrobeBook.load("w2;" + book.save()).known(ARMOR).isEmpty());
    }

    @Test void panesLockAndMismatch() {
        var book = new WardrobeBook();
        var menu = page(1, 3, true);
        var items = new ArrayList<>(contents(menu).items());
        Collections.swap(items, 0, 1);
        book.read(ARMOR, menu, new MenuContents(Optional.of(menu), items), 1, ignored -> OptionalDouble.of(10));
        assertEquals(SetBook.State.EMPTY, book.column(ARMOR, 0).state());
        assertEquals(SetBook.State.LOCKED, book.column(ARMOR, 1).state());
        assertTrue(book.column(ARMOR, 2).pieces().getFirst().value().isEmpty());
        assertEquals(30, book.column(ARMOR, 2).total());
        assertEquals(40, book.column(ARMOR, 4).total());
    }
}
