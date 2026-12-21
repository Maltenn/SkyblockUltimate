package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class SackStockTest {
    @Test
    void zeroIsKnownAndSnapshotIsImmutable() {
        var entry = new SackStock.Entry("Fine Flour", Optional.of("FLOUR"), 0, true, 100);
        var input = new ArrayList<>(List.of(entry));
        var stock = new SackStock(input);
        input.clear();
        assertEquals(entry, stock.forItem("flour").orElseThrow());
        assertEquals(entry, stock.forName("fine flour").orElseThrow());
        assertTrue(stock.forName("Wheat").isEmpty());
        assertThrows(UnsupportedOperationException.class, stock.entries()::clear);
    }
}
