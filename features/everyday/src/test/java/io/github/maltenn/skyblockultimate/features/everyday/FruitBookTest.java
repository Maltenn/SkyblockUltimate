package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class FruitBookTest {
    private static List<String> read(String... lore) {
        return List.copyOf(FruitBook.missing(List.of(lore)));
    }

    @Test
    void readsEveryFormOfTheLore() {
        assertEquals(List.of("Papaya"), read("Ask players.", "", "Name missing:", "Papaya", "", "RARE"));
        assertEquals(List.of("Lime", "Mango"), read("Names missing:", "Lime, Mango"));
        assertEquals(List.of("Blueberry", "Cucumber", "Grapes", "Kiwi", "Lime", "Mango", "Papaya", "Pear"),
                read("Names missing:", "Blueberry, Cucumber, Grapes, Kiwi, Lime, Mango,", "Papaya, Pear", "", "RARE"));
    }

    @Test
    void stopsAtTheEndOfTheList() {
        assertEquals(List.of("Lime", "Mango"), read("Names missing:", "Lime, Mango", "SPECIAL"));
        assertEquals(List.of("Lime"), read("Names missing:", "Lime,", "", "Mango"));
        assertEquals(List.of("Lime"), read("Names missing:", "Lime,", "Right-click a player!", "Mango"));
        assertEquals(List.of(), read("Lime, Mango", "Names missing:"));
        assertEquals(List.of(), read("Lime, Mango", "SPECIAL"));
        assertEquals(List.of(), read());
        var endless = new java.util.ArrayList<>(Collections.nCopies(60, "Lime,"));
        endless.set(0, "Names missing:");
        endless.set(40, "Mango,");
        assertEquals(Set.of("Lime"), FruitBook.missing(endless));
    }

    @Test
    void remembersALimitedNumberOfPlayers() {
        var book = new FruitBook();
        book.ask("First", "Kiwi");
        book.ask("Second", "Kiwi");
        IntStream.range(0, FruitBook.MAX - 2).forEach(i -> book.ask("Player" + i, "Lime"));
        book.ask("First", "Lime");
        book.ask("Newest", "Lime");
        assertEquals(FruitBook.MAX, book.size());
        assertFalse(book.done("Second", Set.of()));
        assertTrue(book.done("First", Set.of("Kiwi")));
        assertFalse(book.done("First", Set.of("Lime")));
        var copy = FruitBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
    }

    @Test
    void damagedSavesKeepTheReadablePart() {
        assertEquals(0, FruitBook.decode("").size());
        assertEquals(0, FruitBook.decode("damaged").size());
        assertEquals("Alex:Kiwi", FruitBook.decode("x: :Lime Alex:Kiwi way_too_long_a_name_here:Lime a:b:c Sam:12").encode());
    }

    @Test
    void namesFitAFewLines() {
        var names = List.of("Blueberry", "Cucumber", "Grapes", "Kiwi", "Lime", "Mango", "Papaya");
        assertEquals(List.of("Blueberry, Cucumber, Grapes", "Kiwi, Lime, Mango, Papaya"), FruitBook.lines(names, 28, 3));
        assertEquals(List.of("Blueberry, Cucumber, Grapes +4"), FruitBook.lines(names, 28, 1));
        assertEquals(List.of("Kiwi"), FruitBook.lines(List.of("Kiwi"), 28, 3));
        assertEquals(List.of(), FruitBook.lines(List.of(), 28, 3));
    }
}
