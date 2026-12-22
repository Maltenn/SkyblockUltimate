package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StonksReadingTest {
    @Test
    void paper() {
        var reading = StonksReading.parse(List.of(
                "▶ TOP 100 - Stock of Stonks x25", "   Minimum Bid: 24,000,002 Coins",
                "★ TOP 500 - 15x Stock of Stonks", " Minimum Bid: 12,000,000 Coins",
                "▶ TOP 1,000 - Stock of Stonks 10x", "Minimum Bid: 6,000,000 Coins",
                "▶ TOP 2,500 - Stock of Stonks x5", "Minimum Bid: 100 Coins",
                "▶ TOP 5,000 - Stock of Stonks x2", "Minimum Bid: 0 Coins",
                "▶ EVERYONE ELSE - 1x Stock of Stonks", "Your current bid: None",
                "Your current position: #1,003", "Auction ends in 1d4h 32m"));
        assertEquals(List.of(25, 15, 10, 5, 2, 1), reading.ranks().stream().map(StonksReading.Rank::count).toList());
        assertEquals("Top 1,000", reading.ranks().get(2).label());
        assertEquals(24000002, reading.ranks().getFirst().minimum());
        for (int i = 3; i < 6; i++) assertEquals(2000000, reading.ranks().get(i).minimum());
        assertEquals(0L, reading.bid());
        assertEquals(1003L, reading.position());
        assertEquals(new StonksReading.Time(102720, 60), reading.left());
    }

    @Test
    void partial() {
        var reading = StonksReading.parse(List.of("Minimum Bid: 5 Coins", "▶ TOP 100 - Stock of Stonks x25",
                "Your current bid: 999999999999999999999 Coins", "Auction ends in 999999999999999999d",
                "Your current position: 123"));
        assertTrue(reading.ranks().isEmpty());
        assertNull(reading.left());
        assertNull(reading.bid());
        assertEquals(123L, reading.position());
        assertEquals(new StonksReading.Time(0, 1), StonksReading.parse(List.of("Auction ends in 00m 0s")).left());
    }
}
