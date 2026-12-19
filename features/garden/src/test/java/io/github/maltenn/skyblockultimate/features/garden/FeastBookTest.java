package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class FeastBookTest {
    private final FeastBook book = new FeastBook();
    private final long now = SkyblockCalendar.EPOCH_SECOND + SkyblockCalendar.YEAR_SECONDS - 100;
    private final List<String> crops = List.of("Melon", "Potato", "Carrot", "Cactus");

    @Test void monthBoundaryAcrossYears() {
        book.readMain(crops, now);
        assertTrue(book.endsAt().isEmpty());
        assertFalse(book.outdated(now + 100));
        assertTrue(book.outdated(now + 100 + 31 * 1200));
        book.clear();
        assertTrue(book.outdated(now));
    }

    @Test void rereadAndExpiry() {
        book.readMain(crops, now);
        var delays = Map.of("Wheat", OptionalLong.of(780), "Pumpkin", OptionalLong.empty());
        book.readAll(delays, now);
        long end = book.endsAt().orElseThrow();
        book.readAll(delays, now + 15);
        assertEquals(end, book.endsAt().orElseThrow());
        assertEquals(0, end % 60);
        assertEquals(5, book.age(now + 20));
        assertTrue(book.outdated(end));
        book.readAll(Map.of("Melon", OptionalLong.of(3600)), end + 1);
        assertTrue(book.current().isEmpty());
        assertEquals(List.of("Melon in 59m 59s"), book.upcoming(end + 1, 4));
    }
}
