package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.util.List;
import org.junit.jupiter.api.Test;

class DepthBookTest {
    @Test void bothDirections() {
        var levels = List.of(new Level(5, 20, 1), new Level(6, 50, 3));
        var buy = new Depth("W", true, levels, 1);
        var sell = new Depth("W", false, levels, 2);
        assertEquals(50, buy.amountBetter(5));
        assertEquals(20, sell.amountBetter(6));
        assertEquals(20, buy.amountAt(5));
        assertEquals(50, sell.amountAt(6));
        assertTrue(buy.covers(5));
        assertFalse(buy.covers(4));
        assertTrue(sell.covers(6));
        assertFalse(sell.covers(7));
    }

    @Test void oldestFirst() {
        var book = new DepthBook();
        for (int i = 29; i > 0; i--)
            book.put(new Depth("P" + i, true, List.of(new Level(1, 4, 1)), i));
        assertTrue(book.get("P1", true).isEmpty());
        assertTrue(book.get("P2", true).isPresent());
        assertTrue(book.get("P2", false).isEmpty());
    }
}
