package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.TuningReadingTest.*;
import static io.github.maltenn.skyblockultimate.features.items.TuningReading.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TuningBookTest {
    private final TuningBook book = new TuningBook();

    @Test void roundedAndStale() {
        var exact = read(stats(strength(34))).orElseThrow();
        var rounded = read(maxwell(item(12, "Icon", "Your tuning:", "+34❁ Strength", "+30❤ Health"))).orElseThrow();
        book.apply(exact, 1);
        book.apply(rounded, 2);
        assertEquals(68, book.stats.get("strength").bonus().orElseThrow());
        assertTrue(book.approximate.contains("health"));
        book.invalidate();
        book.apply(rounded, 3);
        assertTrue(book.stale);
        assertTrue(book.approximate.contains("strength"));
        book.apply(exact, 4);
        assertFalse(book.stale);
        assertEquals(1, book.stats.size());
        assertTrue(book.approximate.isEmpty());
    }

    /** "Read at" is the age of the split, so a menu that shows none does not renew it. */
    @Test void onlyAReadingRenewsTheAge() {
        book.apply(read(stats(strength(34))).orElseThrow(), 1);
        book.apply(read(stats(item(13, "Load", "You are loading:", "Speed: 4"))).orElseThrow(), 5);
        assertEquals(1, book.readAt);
        assertEquals(1, book.loads.size());
        book.apply(read(stats(strength(35))).orElseThrow(), 7);
        assertEquals(7, book.readAt);
    }

    @Test void ratesAndDiff() {
        book.apply(read(stats(strength(34), item(20, "✦ Speed", "Stat has: 2 points"),
                item(13, "Load", "You are loading:", "Speed: 4"))).orElseThrow(), 1);
        assertEquals(2, book.perPoint("strength").orElseThrow());
        assertEquals(5, book.perPoint("health").orElseThrow());
        assertEquals(1, book.perPoint("defense").orElseThrow());
        assertEquals(1.5, book.perPoint("speed").orElseThrow());
        assertTrue(book.perPoint("intelligence").isEmpty());
        assertEquals(List.of(new TuningBook.Change("speed", 2, 4), new TuningBook.Change("strength", 34, 0)),
                book.diff(book.templates.get(13)));
    }

    @Test void roundTripAndRejectPartialData() {
        book.apply(read(stats(strength(34), summary(3), item(13, "Load", "You are loading:",
                "Health: +12 points", "", "Currently selected!"))).orElseThrow(), 55);
        book.apply(read(stats(strength(35))).orElseThrow(), 56);
        String label = book.encode();
        var restored = TuningBook.decode(label);
        assertEquals(label, restored.encode());
        assertEquals(13, restored.selectedSlot);
        assertEquals(book.templates, restored.templates);
        assertEquals(35, restored.assigned().orElseThrow());
        assertTrue(TuningBook.decode(label.substring(0, label.length() - 5)).stats.isEmpty());
        assertTrue(TuningBook.decode("bad!").assigned().isEmpty());
    }
}
