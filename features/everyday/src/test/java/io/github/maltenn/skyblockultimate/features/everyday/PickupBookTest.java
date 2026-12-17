package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.PickupBook.Source.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PickupBookTest {
    private final PickupBook book = new PickupBook(0);

    private PickupBook.Result add(long time, String id, long delta, PickupBook.Source source) {
        return book.accept(time, new PickupBook.Change(id, id, id, delta, source, 10), 8000, Set.of("MENU"));
    }

    private List<PickupBook.Row> rows(long time) {
        return book.rows(time, 8000, 8, true, 0);
    }

    @Test void warmupIgnoreAndRebound() {
        add(2999, "A", 100, INVENTORY);
        add(3000, "MENU", 1, INVENTORY);
        assertTrue(rows(3000).isEmpty());
        add(3000, "A", -5, INVENTORY);
        assertEquals(new PickupBook.Result(0, 0, 50), add(4000, "A", 5, INVENTORY));
        assertTrue(rows(4000).isEmpty());
        add(5000, "A", -2, INVENTORY);
        assertEquals(new PickupBook.Result(3, 3, 50), add(15000, "A", 5, INVENTORY));
        assertEquals(3, rows(15000).getFirst().amount());
    }

    @Test void transfersIncludingExpiredRowsAndMenuMoves() {
        add(3000, "A", -2, INVENTORY);
        add(3100, "A", -4, SHIFT);
        assertEquals(-2, rows(3200).getFirst().amount());
        assertEquals(new PickupBook.Result(0, 0, 20), add(38000, "A", 6, SACK));
        assertTrue(rows(38000).isEmpty());
        add(39000, "B", 5, INVENTORY);
        assertEquals(new PickupBook.Result(0, -5, -50), add(40000, "B", -5, SACK));
        assertTrue(rows(40000).isEmpty());
        add(41000, "B", 4, SHIFT);
        add(42000, "B", -4, SACK);
        add(43000, "C", 8, SACK);
        assertEquals(List.of(new PickupBook.Row("C", "C", 8, 80, true, 0)), rows(43000));
    }

    @Test void newestFirstMergedExpiryAndThreshold() {
        add(3000, "A", 3, INVENTORY);
        add(4000, "B", -4, INVENTORY);
        add(5000, "A", 2, INVENTORY);
        var capped = book.rows(5000, 8000, 1, true, 0);
        assertEquals(1, capped.size());
        assertEquals(5, capped.getFirst().amount());
        assertEquals(0, rows(5000).getFirst().perMinute());
        assertTrue(book.rows(5000, 8000, 8, true, 51).isEmpty());
        add(6000, "A", 1, INVENTORY);
        assertEquals(120, rows(6000).getFirst().perMinute());
        assertEquals(1, rows(13999).size());
        assertTrue(rows(14000).isEmpty());
        add(15000, "C", 2, SACK);
        add(75000, "C", 3, SACK);
        assertEquals(5, rows(75000).getFirst().perMinute());
    }

    @Test void boundedAndTimedOut() {
        for (int i = 0; i < 257; i++) add(3000, "K" + i, -1, SHIFT);
        assertEquals(256, book.pendingCount());
        assertEquals(1, add(3001, "K0", 1, SACK).remaining());
        assertEquals(1, add(38001, "K1", 1, SACK).remaining());
        assertEquals(0, book.pendingCount());
    }
}
