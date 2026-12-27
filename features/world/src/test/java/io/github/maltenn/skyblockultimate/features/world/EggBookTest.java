package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.EggMeal.*;
import static io.github.maltenn.skyblockultimate.features.world.EggBook.State.*;
import static io.github.maltenn.skyblockultimate.features.world.EggClockTest.at;
import org.junit.jupiter.api.Test;

class EggBookTest {
    @Test void cycles() {
        var a = new EggBook();
        assertEquals(UNKNOWN, a.state(LUNCH, at(700)));
        assertTrue(a.spawn(LUNCH, at(660)));
        assertEquals(READY, a.state(LUNCH, at(660)));
        a.collect(LUNCH, at(670), true);
        String saved = a.encode();
        a = EggBook.decode(saved);
        assertEquals(saved, a.encode());
        assertEquals(FOUND, a.state(LUNCH, at(701)));
        assertEquals(UNKNOWN, new EggBook().state(LUNCH, at(701)));
        assertEquals(READY, a.state(LUNCH, at(3100)));
        for (var meal : EggMeal.values()) a.collect(meal, at(3101), false);
        for (var meal : EggMeal.values()) assertEquals(FOUND, a.state(meal, at(3102)));
        assertEquals(1, a.count(at(3102)));
    }

    /** Lunch comes at 700 and is replaced at 3,100. */
    @Test void onlyAnEggWatchedToItsEndIsSurelyMissed() {
        long start = EggClockTest.START;
        var book = new EggBook();
        assertTrue(book.settle(at(3099), start + 900));
        assertEquals(java.util.List.of(false), sure(book, at(3099)), "Breakfast, there before the player");
        assertFalse(book.settle(at(3099), start + 900));
        assertTrue(book.settle(at(3101), start + 700));
        assertEquals(java.util.List.of(false, true), sure(book, at(3101)));
        book.collect(DINNER, at(3200), true);
        assertTrue(book.settle(at(3500), start));
        assertEquals(java.util.List.of(false, true), sure(book, at(3500)), "Dinner was found");
        String saved = book.encode();
        assertEquals(saved, EggBook.decode(saved).encode());
        assertEquals(java.util.List.of(false, true), sure(EggBook.decode(saved), at(3500)));
        // Found in the next round before anybody asked about the last one.
        book.collect(BREAKFAST, at(5200), true);
        book.settle(at(5200), start);
        assertFalse(sure(book, at(5200)).getLast());
        // A save from before this list, a damaged one, and the next Hunt.
        for (String other : java.util.List.of(saved.substring(0, saved.indexOf(';')), saved.substring(0, saved.length() - 5) + "x"))
            assertEquals(EggBook.State.FOUND, EggBook.decode(other).state(DINNER, at(3300)));
        var next = EggClock.at(java.time.Instant.ofEpochSecond(start + 372 * 1200 + 5));
        assertTrue(book.settle(next, start));
        assertTrue(book.missed(next).isEmpty());
    }

    private static java.util.List<Boolean> sure(EggBook book, EggClock clock) {
        return book.missed(clock).stream().map(io.github.maltenn.skyblockultimate.api.skyblock.MissedEggs.Egg::sure).toList();
    }
}
