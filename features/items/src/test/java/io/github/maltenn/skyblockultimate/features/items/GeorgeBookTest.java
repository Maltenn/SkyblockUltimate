package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GeorgeBookTest {
    @Test
    void persistsSecondsAndRejectsCorruption() {
        var data = new HashMap<String, String>();
        var book = new GeorgeBook(new GeorgeBook.Store() {
            public Optional<String> get(String key) { return Optional.ofNullable(data.get(key)); }
            public void put(String key, String value) { data.put(key, value); }
        });
        String pet = "BEE;0";
        book.learn(pet, 2000, Instant.ofEpochSecond(42));
        assertEquals("2000|42", data.get("george:BEE;0"));
        for (long bad : new long[] {0, -1, 10_000_000_001L}) book.learn(pet, bad, Instant.EPOCH);
        assertEquals(2000, book.learned(pet).orElseThrow());
        assertEquals(Instant.ofEpochSecond(42), book.when(pet).orElseThrow());
        for (String bad : new String[] {"42", "0|1", "1|x", "1|2|3", "1|9223372036854775807"}) {
            data.put("george:BEE;0", bad);
            assertTrue(book.learned(pet).isEmpty());
            assertTrue(book.when(pet).isEmpty());
        }
    }
}
