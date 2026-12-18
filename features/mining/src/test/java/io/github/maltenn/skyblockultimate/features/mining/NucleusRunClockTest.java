package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class NucleusRunClockTest {
    private final NucleusRunClock clock = new NucleusRunClock();
    private final Instant now = Instant.EPOCH;

    @Test
    void firstActivityOnly() {
        assertTrue(clock.loot(now).isEmpty());
        clock.activity(now);
        clock.activity(now.plusSeconds(30));
        assertEquals(582, clock.loot(now.plusSeconds(582)).orElseThrow());
        assertTrue(clock.loot(now.plusSeconds(600)).isEmpty());
        clock.activity(now.plusSeconds(650));
        assertTrue(clock.loot(now.plusSeconds(7851)).isEmpty());
    }

    @Test
    void eitherHeaderOrder() {
        clock.bundle(now);
        assertFalse(clock.waiting(now.plusSeconds(5)));
        assertTrue(clock.waiting(now.plusSeconds(6)));
        clock.loot(now.plusSeconds(7));
        assertFalse(clock.waiting(now.plusSeconds(8)));
        clock.bundle(now.plusSeconds(9));
        assertFalse(clock.waiting(now.plusSeconds(20)));
    }
}
