package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

class DragonBookTest {
    @Test
    void history() {
        var counts = new HashMap<String, Long>();
        var labels = new HashMap<String, String>();
        var book = new DragonBook(new DragonBook.Store() {
            public long total(String key) { return counts.getOrDefault(key, 0L); }
            public void add(String key, long amount) { counts.merge(key, amount, Long::sum); }
            public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
            public void setLabel(String key, String value) { labels.put(key, value); }
        });
        assertEquals(0, book.superiorShare());
        assertTrue(book.lastSuperior().isEmpty());
        for (int i = 0; i < 11; i++) {
            book.record(new Altar.Fight(DragonKind.OLD, 2, 8, Map.of(), 6, i != 0), Instant.EPOCH);
        }
        assertEquals(11, book.sinceSuperior());
        book.record(new Altar.Fight(DragonKind.SUPERIOR, 0, 8, Map.of(), 8, true), Instant.EPOCH);
        assertEquals(0, book.sinceSuperior());
        assertEquals(Instant.EPOCH, book.lastSuperior().orElseThrow());
        assertEquals(12, book.total());
        assertEquals(11, book.count(DragonKind.OLD));
        assertEquals(1, book.count(DragonKind.SUPERIOR));
        assertEquals(1.0 / 12, book.superiorShare());
        assertEquals(1, book.withEyes());
        assertEquals(2L, counts.get("my_eyes"));
        assertEquals(10, book.recent().size());
        assertEquals("superior", book.recent().getFirst());
        assertEquals("old", book.recent().getLast());
    }
}
