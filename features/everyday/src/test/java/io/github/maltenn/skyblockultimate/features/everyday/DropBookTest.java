package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class DropBookTest {
    private DropBook book = new DropBook();

    private DropBook.Seen record(String item, boolean shared, long time) {
        return book.record(DropLineTest.parse("RARE DROP! " + item), OptionalDouble.of(5), shared, time);
    }

    @Test
    void intervalsQuantitiesAndPersonalMagicFindSurviveReload() {
        var first = record("Sorrow (+183 Magic Find)", false, 0);
        assertTrue(first.first());
        assertTrue(first.sinceMs().isEmpty());
        assertTrue(first.dropsSince().isEmpty());
        for (int i = 1; i <= 3; i++) record("Other", false, i);
        String saved = book.save();
        book = DropBook.load(saved);
        assertEquals(saved, book.save());
        var next = record("2x sorrow (+999 Magic Find)", true, 90000);
        assertEquals(3, next.total());
        assertEquals(2, next.lsTotal());
        assertEquals(15, next.coins());
        assertEquals(90000, next.sinceMs().orElseThrow());
        assertEquals(3, next.dropsSince().orElseThrow());
        assertEquals(183, next.bestMf().orElseThrow());
        var third = record("Sorrow", false, 100000);
        assertEquals(183, third.avgMf().orElseThrow());
        assertEquals(10000, third.shortestGapMs().orElseThrow());
        assertEquals(50000, third.avgGapMs().orElseThrow());
        assertEquals(190, record("Sorrow (+197 Magic Find)", false, 110000).avgMf().orElseThrow());
    }

    @Test
    void oldestFallsOutAndDamagedBooksStartEmpty() {
        for (int i = 0; i < 512; i++) record("Item " + i, false, i);
        record("Item 0", false, 512);
        record("Item 512", false, 513);
        assertFalse(record("Item 0", false, 514).first());
        assertTrue(record("Item 1", false, 515).first());
        assertEquals(20, book.recent().size());
        assertEquals(book.recent(), DropBook.load(book.save()).recent());
        for (String bad : List.of("v2:abc", "v1:!!!!", book.save().substring(0, 100))) {
            assertEquals(new DropBook().save(), DropBook.load(bad).save());
        }
    }
}
