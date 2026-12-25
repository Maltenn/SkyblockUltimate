package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.OrderBook.HOUR;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.OrderLore.OrderLine;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class OrderBookTest {
    private final OrderBook book = new OrderBook();

    static OrderLine wheat(int fill) {
        return OrderLore.read(OrderLoreTest.icon("BUY Wheat", "Order amount: 10x", "Price per unit: 5 coins",
                "Filled: " + fill + "/10 (" + fill * 10 + "%)", "To claim: " + fill + "x Wheat")).orElseThrow();
    }

    @Test
    void duplicatesAndProgress() {
        book.setup(true, "Wheat", 10, 51, 1);
        book.setup(true, "Wheat", 10, 50, 2);
        book.sync(List.of(wheat(0), wheat(0)), 3);
        var first = book.orders.getFirst();
        assertEquals(2, first.placedAt);
        assertEquals(1, book.orders.getLast().placedAt);
        assertEquals(List.of(first), book.sync(List.of(wheat(10), wheat(0)), 4));
        assertEquals(4, first.progressAt);
        assertTrue(book.sync(List.of(wheat(10)), 5).isEmpty());
        assertEquals(4, first.progressAt);
        assertEquals(1, book.orders.size());
        assertEquals(5, book.lastSync);
    }

    @Test
    void fillsClaimsAndFlip() {
        book.setup(true, "Clay", 4, 24, 1);
        var higher = book.setup(true, "Clay", 4, 25, 2);
        assertSame(higher, book.filled(true, "Clay", 4, 3));
        book.claimed(true, "Clay", 2, 4);
        assertEquals(2, higher.claimable);
        book.claimed(true, "Clay", 2, 5);
        assertFalse(book.orders.contains(higher));
        var unknown = book.filled(true, "Sand", 7, 6);
        assertEquals(OrderBook.Source.CHAT, unknown.source);
        assertTrue(Double.isNaN(unknown.price));
        book.flipped("Sand", 7, 7);
        assertFalse(book.orders.getLast().buy);
        assertTrue(Double.isNaN(book.orders.getLast().price));
        assertEquals(7, book.orders.getLast().amount);
    }

    @Test
    void claimAccountsForUnseenFillsAndNetSaleCoins() {
        book.sync(List.of(wheat(2)), 1);
        book.claimed(true, "Wheat", 4, 2);
        assertEquals(4, book.orders.getFirst().filled);
        assertEquals(30, book.totals(2, 24).coins());
        book.setup(false, "Clay", 10, 1000, 3);
        book.claimed(false, "Clay", 4, 395, 100, 4);
        var offer = book.filled(false, "Clay", 10, 5);
        assertEquals(600, offer.claimable);
        book.claimed(false, "Clay", 6, 592.5, 100, 6);
        assertFalse(book.orders.contains(offer));
    }

    @Test
    void taxInsideTheMenuPayoutIsNotAnotherFill() {
        var offer = book.setup(false, "Clay", 2000, 200_000, 1);
        offer.filled = 1000;
        offer.claimable = 98_750;
        book.claimed(false, "Clay", 1000, 98_750, 100, 2);
        assertEquals(1000, offer.filled);
        assertEquals(0, offer.claimable);
    }

    @Test
    void shortenedNumbersInChatStillFindTheOrder() {
        assertEquals(1000, OrderPatterns.step("202k"));
        assertEquals(100_000, OrderPatterns.step("4.8M"), 1e-6);
        assertEquals(0, OrderPatterns.step("193,088"));
        assertEquals(0, OrderPatterns.step("301.7"));
        // "[Bazaar] Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!"
        var other = book.setup(true, "Nessie Shard", 24, 24 * 150_000, 1);
        var order = book.setup(true, "Nessie Shard", 24, 24 * 201_812.4, 1);
        book.filled(true, "Nessie Shard", 24, 2);
        assertTrue(order.full);
        book.claimed(true, "Nessie Shard", 24, 4_800_000, 100_000, 202_000, 1000, 3);
        assertEquals(List.of(other), book.orders);
    }

    @Test
    void refundsAndAmbiguousRefunds() {
        book.sync(List.of(wheat(2)), 1);
        book.cancelledBuy(40.3);
        assertTrue(book.orders.isEmpty());
        book.setup(false, "Clay", 5, 40, 2);
        book.setup(false, "Clay", 4, 32, 3);
        book.cancelledSell("Clay", 5);
        assertEquals(4, book.orders.getFirst().amount);
        book.cancelledBuy(32);
        assertTrue(book.unsure);
        book.sync(List.of(wheat(0), wheat(0)), 4);
        assertFalse(book.unsure);
        book.cancelledBuy(50);
        assertTrue(book.unsure);
        assertEquals(2, book.orders.size());
    }

    @Test
    void priceEpisodes() {
        var buy = book.setup(true, "Wheat", 10, 50, 1);
        var sell = book.setup(false, "Wheat", 10, 60, 2);
        buy.id = sell.id = "WHEAT";
        assertTrue(refresh(5, 6).isEmpty());
        assertEquals(OrderBook.Rank.TIED, buy.rank);
        assertEquals(List.of(buy, sell), refresh(5.1, 5.9));
        assertTrue(refresh(5.2, 5.8).isEmpty());
        assertTrue(refresh(4, 7).isEmpty());
        assertEquals(List.of(buy), refresh(5.1, 6));
        assertEquals(1, book.totals(5, 24).beaten());
    }

    private List<OrderBook.Tracked> refresh(double buy, double sell) {
        return book.checkPrices(id -> OptionalDouble.of(buy), id -> OptionalDouble.of(sell), 5);
    }

    @Test
    void agesAndTotals() {
        book.sync(List.of(wheat(2)), 1);
        var buy = book.orders.getFirst();
        assertEquals(168 * HOUR + 1, buy.expiresAt);
        assertTrue(buy.estimated);
        assertTrue(buy.expiring(160 * HOUR, 12));
        book.setup(false, "Coal", 5, 33, 24 * HOUR);
        assertEquals(new OrderBook.Totals(2, 1, 0, 1, 40, 33), book.totals(25 * HOUR, 24));
    }
}
