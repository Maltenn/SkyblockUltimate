package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BloodBookTest {
    private final BloodBook book = new BloodBook();

    private void add(String floor, long delay, long arrival) {
        book.add(floor, new BloodBook.Room(delay, arrival, 15, 7, 9000, 15000, 12, 70, 40));
    }

    @Test
    void heKeepsToTheTimeFromTheGreeting() {
        assertTrue(book.prediction("F5", 1000).isEmpty());
        assertTrue(book.usualMove("F5").isEmpty());
        add("F5", 18000, 3000);
        assertEquals(21000, book.usualMove("F5").orElseThrow());
        assertEquals(4000, book.prediction("F5", 17000).orElseThrow());
        add("F5", 17000, 5000);
        add("F5", 19000, 2000);
        assertEquals(21000, book.usualMove("F5").orElseThrow());
        assertEquals(2000, book.prediction("F5", 25000).orElseThrow(), "a late line still leaves the shortest pause");
    }

    @Test
    void flightsAreLearnedFromTwoRooms() {
        assertEquals(BloodTimes.EARLY, book.flight("F5", true));
        add("F5", 1000, 3000);
        assertEquals(BloodTimes.LATE, book.flight("F5", false));
        add("F5", 1000, 3000);
        assertEquals(new BloodTimes.Flight(7, 40), book.flight("F5", false));
        assertEquals(new BloodTimes.Flight(15, 70), book.flight("F5", true));
        assertEquals(BloodTimes.EARLY, book.flight("M5", true));
    }

    @Test
    void olderRowsKeepOnlyWhatStillMeansTheSame() {
        book.read("F5", "2000,3000,6,4,8000,12000,12");
        assertEquals(12000, book.typicalClear("F5").orElseThrow());
        assertFalse(book.measured("F5"));
        assertEquals(0, book.rooms("F5").getFirst().first());
        assertEquals(1, book.rooms("F5").size());
    }

    @Test
    void mobsPerFloor() {
        assertEquals(9, BloodTimes.mobs("E"));
        assertEquals(10, BloodTimes.mobs("F1"));
        assertEquals(16, BloodTimes.mobs("M7"));
        assertEquals(0, BloodTimes.mobs(""));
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
        copy.add("F5", new BloodBook.Room(-1, -1, 0, 0, 5000, 10000, 8, 0, 0));
        copy.reset("M5");
        assertTrue(copy.rooms("M5").isEmpty());
        assertEquals(10000, copy.typicalClear("F5").orElseThrow());
        assertTrue(copy.prediction("F5", 0).isEmpty());
    }
}
