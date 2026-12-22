package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RechargeRateTest {
    private final RechargeRate rate = new RechargeRate();

    @Test
    void medianUsesRisesOnly() {
        rate.feed(2, -2000);
        rate.feed(3, 0);
        rate.feed(3, 3000);
        rate.feed(5, 4000);
        rate.feed(2, 5000);
        rate.feed(3, 65001);
        assertTrue(rate.fullIn(3, 20).isEmpty());
        rate.feed(4, 69001);
        assertEquals(48, rate.fullIn(4, 20).orElseThrow());
        rate.feed(5, 129001);
        assertEquals(60, rate.fullIn(5, 20).orElseThrow());
        assertTrue(rate.fullIn(20, 20).isEmpty());
    }

    @Test
    void miningWhileItRechargesDoesNotShortenTheEstimate() {
        rate.feed(20, 0);
        for (int i = 1; i <= 10; i++) rate.feed(20 - i, 1000 + i * 90);
        rate.feed(11, 2000);
        rate.feed(10, 3900);
        rate.feed(11, 4000);
        assertTrue(rate.fullIn(11, 20).isEmpty(), "part of an interval says nothing");
        rate.feed(12, 6000);
        rate.feed(13, 8000);
        assertEquals(14, rate.fullIn(13, 20).orElseThrow());
    }

    @Test
    void takingItOutBetweenTwoChargesIsNoInterval() {
        for (int i = 0; i < 3; i++) {
            rate.baseline();
            rate.feed(3, i * 10_000);
            rate.feed(4, i * 10_000 + 100);
        }
        assertTrue(rate.fullIn(4, 20).isEmpty());
    }

    @Test
    void keepsOnlyEightIntervals() {
        long now = 0;
        rate.feed(0, now);
        for (int i = 1; i <= 10; i++) {
            now += i * 1000L;
            rate.feed(i, now);
        }
        assertEquals(65, rate.fullIn(10, 20).orElseThrow());
    }
}
