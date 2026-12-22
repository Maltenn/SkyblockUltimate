package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class InfernoLedgerTest {
    private final InfernoLedger book = new InfernoLedger();

    private long read(String fuel, int count) {
        return book.read(1, fuel, count, Map.of()).added();
    }

    @Test void peaksArePerIdAndOpening() {
        assertEquals(0, read("a", 1));
        assertEquals(1, read("a", 2));
        assertEquals(0, read(null, 0));
        assertEquals(0, read("a", 2));
        assertEquals(3, read("b", 3));
        assertEquals(0, read("b", 2));
        assertEquals(0, read("a", 1));
        book.close();
        assertEquals(0, read(null, 0));
        assertEquals(3, read("a", 3));
    }

    @Test void singleStackCollectAllAndNewBaselines() {
        var all = Map.of("a", 128L, "b", 4L);
        var less = Map.of("a", 64L, "b", 4L);
        assertTrue(book.read(1, null, 0, all).loot().isEmpty());
        assertEquals(Map.of("a", 64L), book.read(1, null, 0, less).loot());
        assertEquals(less, book.read(1, null, 0, Map.of()).loot());
        book.read(1, null, 0, all);
        book.close();
        assertTrue(book.read(1, null, 0, less).loot().isEmpty());
        assertTrue(book.read(2, null, 0, Map.of()).loot().isEmpty());
    }
}
