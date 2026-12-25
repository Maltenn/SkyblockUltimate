package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.fishing.RareCreatures.Ended;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class LootshareBookTest {
    private final LootshareBook book = new LootshareBook();
    private final Instant now = Instant.EPOCH;

    private Fight body(int id, double distance, boolean own, boolean damaged) {
        return new Fight(id, SeaCreatureCatalog.byKey("thunder").orElseThrow(), own,
                OptionalLong.of(damaged ? 42 : 100), OptionalLong.of(100), Optional.empty(), distance, true, 0);
    }

    private List<LootshareBook.Event> read(Fight... fights) {
        return book.update(List.of(fights), 30, 1, now);
    }

    private Ended kill(String key, boolean own) {
        return new Ended(SeaCreatureCatalog.byKey(key).orElseThrow(), own, "killed", now,
                Optional.empty(), Optional.empty(), now, true, OptionalLong.empty());
    }

    @Test
    void stableTransitionsAndPriority() {
        read(body(1, 5, true, true), body(2, 9, false, false), body(3, 30, false, true));
        assertEquals(3, book.target().orElseThrow().mobId());
        var exits = read(body(1, 40, true, true), body(2, 39, false, false), body(3, 32, false, true));
        assertEquals(1, exits.size());
        assertEquals(3, assertInstanceOf(LootshareBook.Left.class, exits.getFirst()).mobId());
        for (double d : List.of(33., 31., 30.5, 29.)) {
            assertTrue(read(body(3, d, false, true)).isEmpty());
            assertFalse(book.target().orElseThrow().inside());
        }
        assertInstanceOf(LootshareBook.Entered.class, read(body(3, 28.9, false, true)).getFirst());
        read(body(1, 5, true, true), body(2, 9, false, false));
        assertEquals(2, book.target().orElseThrow().mobId());
        read(body(1, 5, true, true));
        assertTrue(book.target().orElseThrow().own());
    }

    @Test
    void lastVisibleNearestFirstAndFarthestReceipt() {
        read(body(1, 34, false, true), body(2, 16, false, true), body(3, 4, true, true));
        read(new Fight(1, SeaCreatureCatalog.byKey("thunder").orElseThrow(), false,
                OptionalLong.empty(), OptionalLong.empty(), Optional.empty(), 9, false, 0));
        assertTrue(book.target().isEmpty());
        book.ended(List.of(kill("yeti", false), kill("thunder", false), kill("thunder", false),
                kill("thunder", true)), now);
        assertEquals(16, book.received(now).orElseThrow().distance());
        assertFalse(book.received(now.plusSeconds(4)).orElseThrow().inRange());
        assertEquals(34, book.farthestConfirmed());
        assertTrue(book.received(now.plusSeconds(6)).isEmpty());
        var results = book.expire(now.plusSeconds(6));
        assertEquals(3, results.size());
        assertTrue(results.getFirst().received());
        assertTrue(results.getLast().own());
        assertFalse(results.getLast().received());
        book.reset();
        assertEquals(-1, book.farthestConfirmed());
    }

    @Test
    void staleAndReset() {
        read(body(1, 31, false, true));
        assertFalse(book.target().orElseThrow().inside());
        read();
        book.ended(List.of(kill("thunder", false)), now.plusSeconds(10));
        assertFalse(book.pending());
        read(body(2, 20, false, true));
        book.reset();
        assertTrue(book.target().isEmpty());
        assertTrue(book.received(now).isEmpty());
    }
}
