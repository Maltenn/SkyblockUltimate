package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HiveBookTest {
    private final HiveBook book = new HiveBook();
    private final Vec3 a = new Vec3(-4, 64, 0);

    @Test void mergeAndRestore() {
        book.learn(a, 1);
        book.learn(a.add(0, 1, 0), 2);
        assertEquals(1, book.hives().size());
        assertEquals(-1, book.loot(a, false, 3));
        assertEquals(3, book.loot(a, 25, 4));
        book.learn(a.add(5, 0, 0), 5);
        var copy = new HiveBook();
        copy.decode("broken;1,x,2,3,4;" + book.encode() + ";bad");
        assertEquals(book.hives(), copy.hives());
        assertEquals(25, copy.percent(copy.nearest(a, 0).orElseThrow()));
        assertTrue(copy.nearest(a.add(2, 0, 0), 1).isEmpty());
    }

    @Test void seenStates() {
        book.learn(a, 1);
        var hive = book.hives().getFirst();
        assertFalse(book.seenEmpty(hive, 2));
        assertTrue(book.seenFull(hive, 2));
        hive = book.hives().getFirst();
        assertFalse(book.seenFull(hive, 3));
        assertTrue(hive.confirmed() && hive.full());
        assertEquals(0, new HiveTimer(100, 0).remaining(hive, 3));
        var copy = new HiveBook();
        copy.decode(book.encode());
        assertEquals(book.hives(), copy.hives());
        assertTrue(book.seenEmpty(hive, 5));
        hive = book.hives().getFirst();
        assertEquals(5, hive.lastLoot());
        assertTrue(hive.skipLearn());
    }

    @Test void refillTextAndHoneySurviveASave() {
        book.loot(a, false, 1000);
        var hive = book.hives().getFirst();
        assertEquals(60_000, book.remaining(hive, 60_000, 1000));
        assertTrue(book.seenRefilling(hive, 90_000, 2000));
        hive = book.hives().getFirst();
        assertFalse(book.seenRefilling(hive, 90_900, 3000), "the same second again");
        assertTrue(book.shows(hive, true));
        assertEquals(1000, hive.lastLoot(), "a text is not a loot");
        var copy = new HiveBook();
        copy.decode(book.encode());
        var kept = copy.hives().getFirst();
        assertEquals(80_000, copy.remaining(kept, 60_000, 10_000));
        assertTrue(copy.shows(kept));
        assertTrue(copy.seenFull(kept, 5000));
        assertEquals(0, copy.remaining(copy.hives().getFirst(), 60_000, 5000));
        copy.loot(a, false, 6000);
        assertEquals(60_000, copy.remaining(copy.hives().getFirst(), 60_000, 6000));
        assertTrue(copy.shows(copy.hives().getFirst()));
        copy.decode("1,2,3,4,32,5,20;1,2,3,4,2,5,20,x");
        assertTrue(copy.hives().isEmpty());
    }

    @Test void capPrefersConfirmed() {
        book.loot(a, false, 0);
        for (int i = 1; i <= 64; i++) book.learn(a.add(i * 2, 0, 0), i);
        assertEquals(64, book.hives().size());
        assertTrue(book.nearest(a, 0).isPresent());
        assertTrue(book.nearest(a.add(2, 0, 0), 0).isEmpty());
    }

    @Test void queenOnlyClearsLatestRecentLoot() {
        book.loot(a, false, 0);
        book.loot(a.add(3, 0, 0), true, 10);
        var hive = book.queenBee(5010).orElseThrow();
        assertEquals(-1, hive.lastLoot());
        assertTrue(hive.skipLearn());
        assertTrue(book.queenBee(5011).isEmpty());
        assertEquals(0, book.nearest(a, 0).orElseThrow().lastLoot());
        book.loot(hive.position(), false, 6000);
        assertFalse(book.nearest(hive.position(), 0).orElseThrow().skipLearn());
    }
}
