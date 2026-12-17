package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class XpRatesTest {
    private final XpRates rates = new XpRates();

    @Test
    void estimateAfterRoundTrip() {
        rates.learn("A", "Mining", 64, 16);
        rates.learn("B", "Mining", 2, 4);
        rates.learn("C", "Fishing", 10, 1);
        var copy = new XpRates();
        copy.restore("bad;D=:5:2;X=Mining:NaN:1;Y=Fishing:a:1;E=Mining:3:0;" + rates.label());
        assertEquals(rates.label(), copy.label());
        var estimate = copy.estimate(Map.of("A", 128L, "B", 3L, "C", 20L, "?", 1L));
        assertEquals(Map.of("Mining", 38.0, "Fishing", 2.0), estimate.totals());
        assertEquals(List.of("?"), estimate.unknown());
    }

    @Test
    void smoothingAndRejection() {
        for (double xp : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertFalse(rates.learn("A", "Mining", 1, xp));
        }
        assertFalse(rates.learn("A", "Mining", 0, 1));
        assertFalse(rates.learn("A", "Mining", -1, 1));
        for (int i = 1; i <= 6; i++) assertTrue(rates.learn("A", "Mining", 1, i));
        assertEquals(new XpRates.Rate("Mining", 3.6, 5), rates.rate("A").orElseThrow());
        assertFalse(rates.learn("A", "Mining", 1, 37));
        assertFalse(rates.learn("A", "Mining", 1, 0.35));
        rates.learn("B", "Mining", 1, 1);
        rates.learn("B", "Mining", 1, 1);
        assertFalse(rates.learn("B", "Mining", 1, 11));
    }

    @Test
    void boundedOnLoadAndLearning() {
        rates.restore(IntStream.range(0, 257).mapToObj(i -> i + "=Mining:1:" + (i == 42 ? 1 : 2))
                .collect(Collectors.joining(";")));
        assertEquals(256, rates.size());
        assertTrue(rates.rate("42").isEmpty());
        assertFalse(rates.learn("new", "Mining", 1, 1));
        assertEquals(256, rates.size());
    }
}
