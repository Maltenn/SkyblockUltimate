package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrderLoreTest {
    static MenuItem icon(String name, String... lines) {
        return new MenuItem(10, "minecraft:wheat", Optional.empty(), 1, name, List.of(lines));
    }

    @Test
    void plainAndPartial() {
        var empty = OrderLore.read(icon("BUY Wheat", "Order amount: 64x", "Price per unit: 5 coins")).orElseThrow();
        assertEquals(0, empty.filled());
        assertTrue(empty.owner().isEmpty());
        var partial = OrderLore.read(icon("BUY Wheat", "Order amount: 1,500x", "Price per unit: 5 coins",
                "Filled: 1.2k/1.5k (80%)", "To claim: 82x Wheat", "Owner: BlueJay", "Expires in 6h 15m")).orElseThrow();
        assertEquals(1200, partial.filled());
        assertFalse(partial.full());
        assertEquals(82, partial.claimItems());
        assertEquals(0, partial.claimCoins());
        assertEquals("BlueJay", partial.owner().orElseThrow());
        assertEquals(OrderLore.Expiry.SOON, partial.expiry());
        assertEquals(22500000, partial.countdownMillis());
    }

    @Test
    void markerWinsOverRounding() {
        var full = OrderLore.read(icon("SELL Wheat", "Offer amount: 1,521x", "Price per unit: 5 coins",
                "Filled: 1.5k/1.5k (100%)", "7,605 coins to claim!", "Expired")).orElseThrow();
        assertEquals(1521, full.filled());
        assertTrue(full.full());
        assertEquals(7605, full.claimCoins());
        assertEquals(0, full.claimItems());
        assertEquals(OrderLore.Expiry.EXPIRED, full.expiry());
        assertTrue(OrderLore.read(icon("BUY Wheat", "Order amount: 3x")).isEmpty());
        assertTrue(OrderLore.read(icon("BUY Wheat", "Price per unit: 5 coins")).isEmpty());
        assertTrue(OrderLore.read(icon("Go Back")).isEmpty());
    }
}
