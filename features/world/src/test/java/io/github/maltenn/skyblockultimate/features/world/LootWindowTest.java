package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LootWindowTest {
    private final LootWindow window = new LootWindow();

    @Test
    void deadlines() {
        assertFalse(window.pickup(0));
        window.dig(0);
        assertTrue(window.pickup(3000));
        assertFalse(window.pickup(3001));
        assertFalse(window.sack(100));
        window.kill(4000);
        assertTrue(window.pickup(9000));
        assertFalse(window.pickup(9001));
        assertTrue(window.sack(34000));
        assertFalse(window.sack(34001));
        window.share(40000);
        assertTrue(window.pickup(45000));
        assertFalse(window.pickup(45001));
        assertFalse(window.sack(45000));
    }

    @Test
    void oneReceiptPerArrival() {
        window.chat("A", 2, 0);
        assertFalse(window.duplicate("A", 1, 500));
        assertTrue(window.duplicate("A", 2, 10000));
        assertFalse(window.duplicate("A", 2, 10000));
        window.chat("A", 2, 20000);
        assertFalse(window.duplicate("A", 2, 30001));
    }

    @Test
    void purseLimits() {
        window.dig(0);
        assertEquals("", window.purse(1, 10001));
        assertEquals("burrow", window.purse(1500, 10000));
        window.dig(2000);
        window.coins();
        assertEquals("", window.purse(2500, 500));
        window.kill(5000);
        assertEquals("", window.purse(5001, 150001));
        assertEquals("scavenger", window.purse(9000, 150000));
        assertEquals("", window.purse(9001, 1));
    }
}
