package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProgressRateTest {
    private final ProgressRate rates = new ProgressRate();

    @Test
    void windowAndReset() {
        rates.sample("a", 0, 0);
        assertTrue(rates.perHour("a", 0, 900000).isEmpty());
        rates.sample("a", 500, 30000);
        assertTrue(rates.perHour("a", 30000, 900000).isEmpty());
        for (int i = 1; i <= 10; i++) rates.sample("a", i * 1000, i * 60000);
        rates.sample("b", 1, 600000);
        assertEquals(60000, rates.perHour("a", 600000, 900000).orElseThrow());
        rates.sample("a", 10000, 1600000);
        assertTrue(rates.perHour("a", 1600000, 900000).isEmpty());
        rates.sample("a", 100000, 660000);
        assertTrue(rates.perHour("a", 660000, 900000).isEmpty());
        rates.sample("a", 101000, 720000);
        assertTrue(rates.perHour("a", 720000, 900000).isPresent());
        rates.sample("a", 1, 780000);
        assertTrue(rates.perHour("a", 780000, 900000).isEmpty());
    }

    @Test
    void caps() {
        rates.sample("a", 0, 0);
        for (int i = 1; i <= 64; i++) rates.sample("a", 100 + i, i * 60000);
        assertEquals(60, rates.perHour("a", 3840000, 4000000).orElseThrow());
        for (int i = 0; i < 32; i++) rates.sample("b" + i, 1, 3840000);
        assertTrue(rates.perHour("a", 3840000, 4000000).isEmpty());
    }
}
