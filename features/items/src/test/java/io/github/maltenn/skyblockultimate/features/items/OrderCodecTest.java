package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class OrderCodecTest {
    @Test
    void roundTrip() {
        var book = new OrderBook();
        book.sync(List.of(OrderBookTest.wheat(2)), 100);
        var first = book.orders.getFirst();
        first.id = "WHEAT";
        first.owner = "Player";
        first.best = 6.1;
        first.rank = OrderBook.Rank.BEATEN;
        first.beatenAlertAt = 101;
        first.estimated = false;
        first.alertedFilled = first.alertedStale = first.alertedExpiry = true;
        book.filled(false, "Clay\t+%\nSand", 2, 200);
        book.unsure = true;
        String text = OrderCodec.encode(book);
        assertEquals(text, OrderCodec.encode(OrderCodec.decode(text + "\nbad row")));
    }

    @Test
    void badInput() {
        for (String text : List.of("junk", "v1\tbad\tfalse", "v2\t1\tfalse\nunknown", "v1\t3\ttrue\nbroken")) {
            assertTrue(OrderCodec.decode(text).orders.isEmpty());
        }
    }

    /** Older versions saved the id that all books share, which has no price. */
    @Test
    void aSharedIdIsDropped() {
        var book = new OrderBook();
        book.sync(List.of(OrderBookTest.wheat(2)), 100);
        book.orders.getFirst().id = "ENCHANTED_BOOK";
        assertEquals("", OrderCodec.decode(OrderCodec.encode(book)).orders.getFirst().id);
    }
}
