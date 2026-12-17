package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class WeatherBookTest {
    private final WeatherBook book = new WeatherBook();
    private static final String DEN = "spiders_den";

    private void read(String island, long seconds, String... lines) {
        book.observe(island, WeatherPatterns.read(List.of(lines)).orElseThrow(), "tab", seconds * 1000,
                !book.islands().contains(island));
    }

    @Test
    void boundedAndExact() {
        read(DEN, 0, "Rain");
        assertTrue(book.next(DEN, 0).isEmpty());
        read(DEN, 600, "Clear");
        var first = book.history(DEN, "rain").getFirst();
        assertFalse(first.exactStart());
        assertTrue(first.exactEnd());
        assertEquals(3000000, book.next(DEN, 600000).orElseThrow().startsAt());
        read(DEN, 3050, "Rain");
        assertEquals(6600000, book.next(DEN, 3050000).orElseThrow().startsAt());
        read(DEN, 4300, "Clear");
        read(DEN, 6800, "Rain");
        assertEquals(10400000, book.next(DEN, 6800000).orElseThrow().startsAt());
    }

    @Test
    void phaseAndPersistence() {
        read(DEN, 0, "Clear");
        read(DEN, 10, "Rain");
        var list = book.upcoming(DEN, 10000, 5);
        assertEquals(3, list.size());
        assertEquals(3610000, list.getFirst().startsAt());
        assertEquals("rain", list.getFirst().type());
        assertEquals("thunderstorm", list.get(1).type());
        read("galatea", 20, "Clear", "Next: Blizzard II in 15m");
        var copy = WeatherBook.decode(book.encode());
        assertEquals(book.encode(), copy.encode());
        assertEquals(list, copy.upcoming(DEN, 10000, 3));
        assertEquals("tab", copy.next("galatea", 20000).orElseThrow().source());
        assertTrue(copy.current(DEN, 20000).isEmpty());
        for (String bad : List.of("?", "I", "I hub -1\nW rain 2 oops", "I hub 0\nF rain 9 1"))
            assertTrue(WeatherBook.decode(bad).islands().isEmpty());
    }

    @Test
    void medianIgnoresOutliersAndPark() {
        for (String island : List.of("the_park", "galatea")) {
            read(island, 0, "Clear");
            read(island, 10, "Rain");
            assertTrue(book.next(island, 10000).isEmpty());
            for (long start : List.of(110L, 710L, 1610L, 100000L)) {
                read(island, start - 20, "Clear");
                read(island, start, "Rain");
            }
        }
        assertTrue(book.next("the_park", 100000000).isEmpty());
        var next = book.forecasts("galatea", 100000000).stream()
                .filter(f -> f.type().equals("rain")).findFirst().orElseThrow();
        assertEquals("learned", next.source());
        assertEquals(100750000, next.startsAt());
        assertEquals(101480000, next.endsAt().orElseThrow());
    }

    @Test
    void caps() {
        for (int i = 0; i < 15; i++) read("island" + i, i, "Rain");
        for (int i = 0; i < 20; i++) read("hub", i, i % 2 == 0 ? "Rain" : "Clear");
        assertEquals(12, book.islands().size());
        assertEquals(8, book.history("hub", "rain").size());
    }
}
