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

    @Test
    void rememberedOfferNeedsANameAndExpiresAtOpen() {
        for (String name : List.of("", "Other", "Player")) {
            watch.open("Player", now);
            watch.accept(quote(true, 200), now);
            watch.cancel(now);
            watch.open(name, now.plusSeconds(name.equals("Player") ? 121 : 1));
            watch.accept(quote(true, 100), now.plusSeconds(122));
            assertTrue(watch.difference().isEmpty());
            watch.reset();
        }
        watch.open("Player", now);
        watch.accept(quote(true, 200), now);
        watch.close(now);
        watch.open("pLaYeR", now.plusSeconds(120));
        watch.accept(quote(true, 100), now.plusSeconds(130));
        assertEquals(-100, watch.difference().orElseThrow().coinsDelta());
        assertFalse(watch.firstAlert());
    }

    @Test
    void onlyFullNonemptySnapshotsCount() {
        var old = quote(true, 2000000);
        var less = quote(true, 100);
        var partial = new TradeQuote(less.you(), less.them(), true);
        watch.open("Player");
        watch.accept(old, now);
        watch.accept(partial, now);
        watch.accept(quote(false, 0), now);
        watch.cancel();
        watch.open("Player");
        watch.accept(partial, now);
        assertTrue(watch.difference().isEmpty());
        watch.accept(quote(false, 0), now);
        assertTrue(watch.difference().isEmpty());
        watch.accept(less, now);
        assertTrue(watch.firstSwitch());
        assertTrue(watch.firstAlert());
        assertEquals(-1999900, watch.difference().orElseThrow().valueDelta());
        watch.accept(old, now);
        assertTrue(watch.difference().isEmpty());
        watch.accept(less, now);
        assertFalse(watch.firstSwitch());
        assertFalse(watch.firstAlert());
    }

    @Test
    void smallerStackOrMissingUpgradeEvenWithSameKey() {
        var menu = menu(slot(5, "A", "Rare"));
        var single = quote(true, 0);
        var two = TradeQuote.of(menu, List.of(item("A", "Rare", 2)), prices, null);
        assertNull(TradeSwitch.compare(single.them(), two.them(), now, 1));
        var smaller = TradeSwitch.compare(two.them(), single.them(), now, 1);
        assertEquals(-3000000, smaller.change().valueDelta());
        assertTrue(smaller.alert());
        var upgraded = io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.parseJson(
                        "{\"id\":\"A\",\"modifier\":\"fabled\"}"), "Rare", List.of(), 1).orElseThrow();
        var before = TradeQuote.of(menu, List.of(upgraded), prices, null);
        assertEquals(TradeQuote.signature(single.them()), TradeQuote.signature(before.them()));
        var swap = TradeSwitch.compare(before.them(), single.them(), now, 1);
        assertNotNull(swap);
        assertFalse(swap.alert());
    }
}
