package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScrapStatsTest {
    @Test
    void ratesAndAverages() {
        assertTrue(ScrapStats.perHour(1, 59).isEmpty());
        assertEquals(60, ScrapStats.perHour(1, 60).orElseThrow());
        assertEquals(3, ScrapStats.perHour(3, 3600).orElseThrow());
        assertEquals(32, ScrapStats.average(63, 2).orElseThrow());
        assertTrue(ScrapStats.average(0, 0).isEmpty());
        assertEquals(75, ScrapStats.shareWithScrap(3, 4).orElseThrow());
        assertTrue(ScrapStats.shareWithScrap(0, 0).isEmpty());
    }

    @Test
    void zeroIsARealBest() {
        assertTrue(ScrapStats.best(Optional.empty()).isEmpty());
        assertTrue(ScrapStats.best(Optional.of("bad")).isEmpty());
        assertEquals(0, ScrapStats.best(Optional.of("0")).orElseThrow());
    }
}
