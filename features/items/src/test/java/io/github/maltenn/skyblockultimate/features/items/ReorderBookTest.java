package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class ReorderBookTest {
    @Test
    void newestThreeSelectionSetupExpiryAndProfileReset() {
        var book = new ReorderBook();
        book.add(new CancelledOrder(true, "Clay", "", 1, OptionalDouble.empty(), 0));
        book.add(new CancelledOrder(false, "Coal", "", 2, OptionalDouble.empty(), 1));
        book.add(new CancelledOrder(true, "Wheat", "", 3, OptionalDouble.empty(), 2));
        book.add(new CancelledOrder(true, "Wheat", "", 4, OptionalDouble.empty(), 3));
        assertTrue(book.setup(true, "Clay").isEmpty());
        assertEquals(4, book.active(null, 4, 1).amount());
        assertEquals(2, book.active("coal", 4, 1).amount());
        assertTrue(book.setup(false, "Wheat").isEmpty());
        assertEquals(4, book.setup(true, "wheat").orElseThrow().amount());
        assertEquals(3, book.active("Coal", 60001, 1).amount());
        assertNull(book.active(null, 60002, 1));
        book.add(new CancelledOrder(true, "Clay", "", 1, OptionalDouble.empty(), 60003));
        book.clear();
        assertNull(book.active(null, 60004, 1));
    }
}
