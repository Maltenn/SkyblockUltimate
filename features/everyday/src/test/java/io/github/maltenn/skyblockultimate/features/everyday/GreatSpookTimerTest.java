package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class GreatSpookTimerTest {
    private final GreatSpookTimer timer = new GreatSpookTimer();
    private final Instant start = Instant.EPOCH;

    @Test
    void liveFearAndBaseline() {
        assertFalse(timer.readyOnce(start));
        timer.spawned(start);
        assertEquals(360, timer.secondsLeft(start));
        timer.fear(OptionalLong.of(20));
        assertEquals(300, timer.secondsLeft(start));
        timer.baseline(start.plusSeconds(300));
        assertFalse(timer.readyOnce(start.plusSeconds(301)));
    }

    @Test
    void neverShorterThanFifteenSecondsAndRearmed() {
        timer.fear(OptionalLong.of(121));
        timer.spawned(start);
        assertEquals(15, timer.secondsLeft(start));
        assertFalse(timer.readyOnce(start.plusSeconds(14)));
        assertTrue(timer.readyOnce(start.plusSeconds(15)));
        assertFalse(timer.readyOnce(start.plusSeconds(15)));
        timer.spawned(start.plusSeconds(16));
        assertTrue(timer.readyOnce(start.plusSeconds(31)));
    }
}
