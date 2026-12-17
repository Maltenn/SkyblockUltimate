package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class FillHistoryTest {
    private final FillHistory history = new FillHistory();

    @Test void distinctReadingsAndTimeAtTop() {
        var e = history.entry("w");
        e.read(0, 5);
        e.read(4, 5);
        e.read(0, 100005);
        assertTrue(history.ratePerHour("w").isEmpty());
        e.read(8, 300005);
        assertEquals(96, history.ratePerHour("w").orElseThrow());
        e.read(9, 600004);
        assertTrue(history.ratePerHour("w").isEmpty());
        e.read(6, 900004);
        assertTrue(history.ratePerHour("w").isEmpty());
        e.top(true, 17);
        e.top(true, 24);
        assertEquals(17, e.tiedSince);
        e.top(false, 40);
        assertEquals(0, e.tiedSince);
    }

    @Test void lateProductIdPreservesRate() {
        var order = new OrderBook.Tracked(true, "Wheat", 64, 5, 1);
        history.entry(FillHistory.key(order)).read(0, 1000);
        order.id = "WHEAT";
        history.resolved(order);
        history.entry(FillHistory.key(order)).read(32, 1000 + OrderBook.HOUR);
        assertEquals(32, history.ratePerHour(FillHistory.key(order)).orElseThrow());
        assertEquals(1, history.all().size());
    }

    @Test void forgetAndCap() {
        for (int i = 0; i < 30; i++) history.entry("o" + i);
        assertEquals(28, history.all().size());
        history.forget(Set.of("o0", "o29"));
        assertEquals(1, history.all().size());
        assertEquals("o29", history.all().iterator().next().getKey());
    }
}
