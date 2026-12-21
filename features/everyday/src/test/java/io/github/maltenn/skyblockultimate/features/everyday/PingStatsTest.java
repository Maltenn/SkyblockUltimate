package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;

class PingStatsTest {
    private final PingStats stats = new PingStats();

    private void sample(long at, Integer listed, Long... pings) {
        stats.accept(new ConnectionSample(at, 1000, null, null, null, null, null, null, null,
                List.of(pings), listed, 50, false));
    }

    @Test void robustAndExpires() {
        sample(0, null);
        assertNull(stats.ping());
        sample(1000, 150, 40L, 42L, 50L, 44L, 900L);
        assertEquals(44, stats.ping());
        assertEquals(7, stats.jitter());
        sample(15999, 200);
        assertEquals("pong", stats.source());
        sample(16000, 98);
        assertEquals(98, stats.ping());
        assertEquals("listed", stats.source());
        assertNull(stats.jitter());
        sample(16500, 1);
        assertNull(stats.ping());
        sample(17000, null);
        assertNull(stats.source());
    }
}
