package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProtectorBookTest {
    @Test
    void independentRecordsAndCappedAverage() {
        var labels = new HashMap<String, String>();
        var counts = new HashMap<String, Long>();
        var book = new ProtectorBook(new ProtectorBook.Store() {
            public long total(String key) { return counts.getOrDefault(key, 0L); }
            public void add(String key, long amount) { counts.merge(key, amount, Long::sum); }
            public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
            public void setLabel(String key, String value) { labels.put(key, value); }
        });
        assertEquals(0, book.averageZealots());
        book.record(new ProtectorFight.Result(2, 1, 2, 0, 200, false, List.of()), Instant.EPOCH);
        book.record(new ProtectorFight.Result(4, 1, 2, 101, 250, false, List.of()), Instant.ofEpochSecond(5));
        assertEquals(2, book.fights());
        assertEquals(1, book.top3());
        assertEquals(2, book.bestPlace());
        assertEquals(250, book.bestWeight());
        assertEquals(50, book.averageZealots());
        assertEquals("5", labels.get("last"));
    }
}
