package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlotsTest.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeWatchTest {
    private final Instant now = Instant.EPOCH;
    private final TradeWatch watch = new TradeWatch();
    private final FixedPrices prices = new FixedPrices().lowestBin("A", 3000000);

    private TradeQuote quote(boolean offered, int coins) {
        var payment = slot(0, null, "3M coins");
        var money = slot(6, null, coins + " coins");
        return offered ? TradeQuote.of(menu(payment, money, slot(5, "A", "Rare")),
                List.of(item("A", "Rare", 1)), prices, null)
                : TradeQuote.of(menu(payment, money), List.of(), prices, null);
    }

    @Test
    void transitions() {
        watch.open("Player");
        var fair = quote(true, 0);
        var loss = quote(false, 0);
        assertTrue(watch.accept(fair, now).changes().isEmpty());
        assertTrue(watch.accept(new TradeQuote(loss.you(), loss.them(), true), now).changes().isEmpty());
        var removal = watch.accept(loss, now);
        assertTrue(removal.badDeal());
        assertEquals(1, removal.changes().size());
        assertEquals(-3000000, removal.changes().getFirst().valueDelta());
        assertEquals(fair.them().entries(), removal.changes().getFirst().removed());
        assertEquals(new TradeWatch.Events(List.of(), false), watch.accept(loss, now));
        var money = watch.accept(quote(false, 100), now);
        assertFalse(money.badDeal());
        assertEquals(100, money.changes().getFirst().coinsDelta());
        assertEquals(100, money.changes().getFirst().valueDelta());
        var addition = watch.accept(quote(true, 100), now).changes().getFirst();
        assertEquals(3000000, addition.valueDelta());
        assertEquals(fair.them().entries(), addition.added());
        assertTrue(watch.recent(TradeSlots.Side.THEM, now.plusSeconds(9), 10).isPresent());
        assertTrue(watch.recent(TradeSlots.Side.THEM, now.plusSeconds(10), 10).isEmpty());
        assertTrue(watch.accept(loss, now.plusSeconds(10)).badDeal());
        watch.open("Other");
        assertTrue(watch.changedSeconds(now).isEmpty());
        assertTrue(watch.accept(fair, now).changes().isEmpty());
    }

    @Test
    void pairedOnceInEitherOrder() {
        var fair = quote(true, 0);
        watch.open("Player");
        watch.accept(fair, now);
        assertTrue(watch.completed("Other", now).isEmpty());
        assertTrue(watch.completed("Player", now).isEmpty());
        assertEquals(fair, watch.close(now.plusSeconds(5)).orElseThrow().quote());
        assertTrue(watch.completed("Player", now.plusSeconds(5)).isEmpty());
        for (int delay : List.of(2, 6)) {
            watch.open("Player");
            watch.accept(fair, now);
            assertTrue(watch.close(now).isEmpty());
            assertEquals(delay <= 5, watch.completed("Player", now.plusSeconds(delay)).isPresent());
            assertTrue(watch.completed("Player", now.plusSeconds(delay)).isEmpty());
        }
        watch.open("Player");
        watch.accept(fair, now);
        watch.close(now);
        watch.cancel();
        assertTrue(watch.completed("Player", now).isEmpty());
        watch.open("Player");
        watch.close(now);
        assertTrue(watch.completed("Player", now).isEmpty());
    }
}
