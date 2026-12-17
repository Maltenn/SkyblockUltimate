package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;

class ServerRateTest {
    private final ServerRate rate = new ServerRate();

    private void sample(int second, Long time, int ticks) {
        long at = second * 1000L;
        rate.accept(new ConnectionSample(at, 1000, ticks, 50L, 0L, null, null, time,
                time == null ? null : at, null, null, 50, second == 0), 10);
    }

    @Test void counterAndReset() {
        for (int i = 0; i < 3; i++) sample(i, 20L * i, 20);
        assertNull(rate.tps());
        sample(3, 60L, 20);
        assertEquals(20, rate.tps());
        assertEquals("time", rate.source());
        sample(4, 1L, 20);
        assertNull(rate.tps());
        sample(5, 500L, 20);
        assertNull(rate.tpsNow());
        for (int i = 6; i <= 8; i++) sample(i, 500L + 10 * (i - 5), 20);
        assertEquals(10, rate.tps());
        assertEquals(10, rate.tpsNow());
        assertEquals(15, rate.sessionAverage());
    }

    @Test void shortestWindowAndLateClose() {
        for (int i = 0; i < 5; i++) {
            rate.accept(new ConnectionSample(i * 1000L + 250, 1000, 10, 50L, 0L, null, null,
                    i * 20L, i * 1000L, null, null, 50, false), 3);
        }
        assertEquals(20, rate.tps());
        assertEquals("time", rate.source());
    }

    @Test void burstAndFallback() {
        sample(0, null, 20);
        sample(1, null, 0);
        assertNull(rate.tps());
        sample(2, null, 40);
        assertEquals("ticks", rate.source());
        assertEquals(20, rate.tps());
        sample(3, null, 60);
        assertEquals(20, rate.tps());
        for (int i = 0; i < 4; i++) sample(i, 22L * i, 10);
        assertEquals(20, rate.tps());
    }
}
