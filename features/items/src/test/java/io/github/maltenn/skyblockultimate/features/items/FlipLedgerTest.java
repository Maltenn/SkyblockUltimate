package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.FlipLedger.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class FlipLedgerTest {
    private final FlipLedger ledger = new FlipLedger();
    private long now = 1000;
    private boolean buys;
    private boolean sales = true;

    private Trade chat(String suffix) {
        var patterns = new ArrayList<>(OrderPatterns.CHAT);
        patterns.add(BazaarLimitPatterns.INSTANT);
        String line = "[Bazaar] " + suffix;
        for (var pattern : patterns) {
            var matcher = pattern.compiled().matcher(line);
            if (matcher.matches()) return ledger.apply(new TextMatch(pattern, line, matcher.toMatchResult()),
                    ++now, ledger.rate(125), buys, sales);
        }
        throw new AssertionError(line);
    }

    private void order() { chat("Buy Order Setup! 6x Coal for 60 coins."); }
    private void claim(int n) { chat("Claimed " + n + "x Coal worth " + n * 10 + " coins bought for 10 each!"); }
    private Sale sell() { return (Sale) chat("Claimed 59 coins from selling 3x Coal at 20 each!"); }

    @Test
    void partial() {
        order();
        for (int i = 1; i <= 3; i++) {
            claim(2);
            assertEquals(60 - i * 20, ledger.locked());
            assertEquals(i * 20, ledger.stock());
        }
        assertEquals(1, ledger.lots.size());
        chat("Sell Offer Setup! 6x Coal for 120 coins.");
        chat("Sell Offer Setup! 6x Coal for 180 coins.");
        assertEquals(58.8, ledger.expected(.01), .001);
        for (int i = 1; i <= 2; i++) {
            var sale = sell();
            assertTrue(sale.taxKnown());
            assertEquals(1, sale.result().tax());
            assertEquals(30, sale.result().cost());
            assertEquals(59, sale.result().revenue());
            assertEquals(29 * i, ledger.session.get("Coal").profit());
            assertEquals(60 - 30 * i, ledger.stock());
        }
        assertEquals(1, ledger.orders.size());
    }

    @Test
    void button() {
        order();
        chat("Order Flipped! 6x Coal for 13.0 coins of total expected profit.");
        assertEquals(0, ledger.locked());
        assertEquals(13, ledger.expected(.01));
        assertEquals(29, sell().result().profit());
        assertEquals(6.5, ledger.expected(.01));
        sell();
        assertTrue(ledger.orders.isEmpty());
        chat("Order Flipped! 6x Coal for 13.0 coins of total expected profit.");
        assertTrue(ledger.unsure);
        assertEquals(0, ledger.stock());
    }

    @Test
    void oldestAndUnmatched() {
        claim(2);
        chat("Claimed 2x Coal worth 60 coins bought for 30 each!");
        assertEquals(50, sell().result().cost());
        var sale = sell();
        assertEquals(1, sale.result().sold());
        assertEquals(59.0 / 3 - 30, sale.result().profit(), .001);
        assertEquals(118.0 / 3, sale.unmatched(), .001);
        assertEquals(59, sell().unmatched());
        assertEquals(4, ledger.totals.get("Coal").sold());
    }

    @Test
    void shortForms() {
        String line = "Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!";
        chat(line);
        assertTrue(ledger.lots.getFirst().approx());
        var sale = (Sale) chat("Claimed 4800000 coins from selling 24x Nessie Shard at 200000 each!");
        assertFalse(sale.taxKnown());
        assertFalse(sale.exact());
        assertTrue(ledger.approximate);
        chat("Buy Order Setup! 24x Nessie Shard for 4848000 coins.");
        chat(line);
        assertFalse(ledger.lots.getFirst().approx());
        assertEquals(4848000, ledger.stock());
        assertEquals(0, ledger.locked());
        chat("Claimed 2x Coal worth 2k coins bought for 999 each!");
        assertEquals(999, ledger.lots.getLast().unit());
        assertFalse(ledger.lots.getLast().approx());
    }

    @Test
    void instantAndQuotes() {
        String buy = "Bought 2x Coal for 100 coins!";
        String sell = "Sold 2x Coal for 80 coins!";
        assertNull(chat(buy));
        buys = true;
        chat(buy);
        chat("Bought 1x Clay for 4 coins!");
        var quote = ledger.quote(.01, item -> item.equals("Coal") ? 60 : 0);
        assertEquals(118.8, quote.now(), .001);
        assertEquals(100, quote.basis());
        assertEquals(1, quote.missing());
        sales = false;
        assertNull(chat(sell));
        sales = true;
        var sale = (Sale) chat(sell);
        assertEquals(-21, sale.result().profit());
        assertEquals(1, sale.result().tax());
        ledger.readRate = .01;
        assertEquals(.01, ledger.rate(125));
        assertEquals(-21, ledger.session.get("Coal").profit());
    }

    @Test
    void cancels() {
        String cancel = "Cancelled! Refunded 60 coins from cancelling Buy Order!";
        order();
        chat(cancel);
        assertEquals(0, ledger.locked());
        assertFalse(ledger.unsure);
        chat(cancel);
        assertTrue(ledger.unsure);
        ledger.unsure = false;
        order();
        order();
        chat(cancel);
        assertTrue(ledger.unsure);
        assertEquals(120, ledger.locked());
        claim(6);
        chat("Sell Offer Setup! 6x Coal for 120 coins.");
        chat("Cancelled! Refunded 6x Coal from cancelling Sell Offer!");
        assertEquals(60, ledger.stock());
        assertEquals(0, ledger.expected(.01));
    }

    @Test
    void expiryAndBadAmounts() {
        chat("Buy Order Setup! 0x Coal for 5 coins.");
        chat("Buy Order Setup! 1x Coal for 0 coins.");
        chat("Buy Order Setup! 1x Coal for 9999999999999999999999999 coins.");
        assertTrue(ledger.orders.isEmpty());
        claim(6);
        long acquired = now;
        chat("Claimed 1 coins from selling 0x Coal at 1 each!");
        assertEquals(0, ledger.expire(acquired + 86400001, 0));
        assertEquals(0, ledger.expire(acquired + 86400000, 1));
        assertEquals(60, ledger.expire(acquired + 86400001, 1));
        assertEquals(0, ledger.stock());
    }

    @Test
    void caps() {
        buys = true;
        for (int i = 0; i < 201; i++) {
            order();
            chat("Bought 2x Product" + i + " for 10 coins!");
            chat("Sold 1x Product" + i + " for 8 coins!");
        }
        assertEquals(40, ledger.orders.size());
        assertEquals(200, ledger.lots.size());
        assertEquals(40, ledger.totals.size());
        assertTrue(ledger.totals.containsKey("Other"));
        assertEquals(201, ledger.totals.values().stream().mapToLong(ItemResult::sold).sum());
    }
}
