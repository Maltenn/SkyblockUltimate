package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class DianaCrownWatchTest {
    private final DianaCrownWatch watch = new DianaCrownWatch();

    private DianaCrownWatch.Gain sample(String key, long count) {
        return watch.sample(new DianaCrownReading(key, count, OptionalDouble.empty(), DianaCrownReading.Source.ATTRIBUTE));
    }

    @Test
    void changesAndCopies() {
        assertEquals(0, sample("a", 400).coins());
        assertEquals(50, sample("a", 450).coins());
        watch.reset();
        assertEquals(0, sample("a", 450).coins());
        assertEquals(0, sample("b", 700).coins());
        assertEquals(0, sample("b", 100).coins());
        assertEquals(20, sample("b", 120).coins());
        watch.reset();
        assertEquals(0, sample("b", 500).coins());
    }

    @Test
    void boundaries() {
        sample("", 9_999_999);
        for (long step : List.of(10_000_000L, 100_000_000L)) {
            assertTrue(sample("", step).digit());
            assertFalse(sample("", step + 1).digit());
        }
        sample("", 900_000_000);
        assertEquals(new DianaCrownWatch.Gain(100_000_000, true, true), sample("", 1_200_000_000));
        var none = new DianaCrownWatch.Gain(0, false, false);
        assertEquals(none, sample("", 1_300_000_000));
        assertEquals(none, sample("b", 1_000_000_000));
        assertEquals(none, sample("b", 1_000_050_000));
    }
}
