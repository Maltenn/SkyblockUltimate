package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class BroodBookTest {
    @Test
    void history() {
        var counters = new HashMap<String, Long>();
        var labels = new HashMap<String, String>();
        var book = new BroodBook(new BroodBook.Store() {
            public void add(String key) { counters.merge(key, 1L, Long::sum); }
            public long total(String key) { return counters.getOrDefault(key, 0L); }
            public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
            public void setLabel(String key, String value) { labels.put(key, value); }
        });
        assertEquals(0, book.spawns());
        assertTrue(book.lastKill().isEmpty());
        book.kill(false, -1, Instant.EPOCH);
        assertTrue(book.fastest().isEmpty());
        for (int seconds : List.of(20, 8, 13)) {
            book.spawn(Instant.EPOCH);
            book.kill(true, seconds, Instant.ofEpochSecond(seconds));
        }
        assertEquals(3, book.spawns());
        assertEquals(4, book.killsSeen());
        assertEquals(3, book.killsNear());
        assertEquals(13L, book.lastKill().orElseThrow());
        assertEquals(8L, book.fastest().orElseThrow());
    }
}
