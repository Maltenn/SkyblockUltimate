package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PrecisionUptimeTest {
    @Test void roundsOnlyAfterOneSecondAndResetsIndependently() {
        var block = new PrecisionUptime();
        var session = new PrecisionUptime();
        for (var counter : java.util.List.of(block, session)) {
            counter.sample(999, false);
            assertTrue(counter.percent().isEmpty());
            counter.sample(1, false);
            assertEquals(0L, counter.percent().orElseThrow());
            counter.sample(2000, true);
            assertEquals(67L, counter.percent().orElseThrow());
        }
        block.reset();
        assertTrue(block.percent().isEmpty());
        assertEquals(67L, session.percent().orElseThrow());
    }
}
