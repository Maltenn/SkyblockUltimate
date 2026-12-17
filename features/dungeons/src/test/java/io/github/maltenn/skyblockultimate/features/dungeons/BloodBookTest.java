package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BloodBookTest {
    private final BloodBook book = new BloodBook();

    private void add(String floor, long delay, long arrival) {
        book.add(floor, new BloodBook.Room(delay, arrival, 4, 7, 9000, 15000, 12));
    }

    @Test
    void learnsThenRefits() {
        assertTrue(book.prediction("F5", 1000).isEmpty());
        assertTrue(book.distance("F5", 1).isEmpty());
        add("F5", 1000, 3000);
        assertEquals(4000, book.prediction("F5", 2000).orElseThrow());
        add("F5", 2000, 5000);
        assertEquals(4500, book.prediction("F5", 2000).orElseThrow());
        add("F5", 3000, 7000);
        assertEquals(6000, book.prediction("F5", 2500).orElseThrow());
        assertEquals(7, book.distance("F5", 2).orElseThrow());
    }

    @Test
    void persistence() {
        for (int i = 0; i < 12; i++) add("M5", i, 2000);
        var copy = new BloodBook();
        copy.read("M5", book.label("M5"));
        assertEquals(10, copy.rooms("M5").size());
        assertEquals(2, copy.rooms("M5").getFirst().delay());
        copy.read("F5", book.label("M5") + ";oops");
        assertTrue(copy.rooms("F5").isEmpty());
        copy.add("F5", new BloodBook.Room(-1, -1, 0, 0, 5000, 10000, 8));
        copy.reset("M5");
        assertTrue(copy.rooms("M5").isEmpty());
        assertEquals(10000, copy.typicalClear("F5").orElseThrow());
        assertTrue(copy.prediction("F5", 0).isEmpty());
    }
}
