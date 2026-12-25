package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.fishing.KillTimes.Measured;
import io.github.maltenn.skyblockultimate.features.fishing.RareCreatures.Ended;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class KillTimesTest {
    private static final Instant START = Instant.EPOCH;
    private static final Optional<Instant> FULL = Optional.of(START.plusSeconds(4));
    private static final Optional<Instant> HIT = Optional.of(START.plusMillis(4100));

    private static Optional<Measured> measure(Optional<Instant> hit, Optional<Instant> full,
                                              boolean fresh, String reason) {
        return KillTimes.measure(new Ended(SeaCreatureCatalog.byKey("sea_walker").orElseThrow(),
                true, reason, START, hit, full, START.plusMillis(4500), fresh, OptionalLong.of(100)));
    }

    @Test
    void separatesIdleTimeAndBoundsOneHit() {
        assertEquals(new Measured(400, 4500, false, true), measure(HIT, FULL, true, "killed").orElseThrow());
        assertEquals(new Measured(500, 4500, true, true),
                measure(Optional.empty(), FULL, true, "killed").orElseThrow());
        assertTrue(measure(Optional.empty(), Optional.empty(), false, "killed").isEmpty());
        assertFalse(measure(HIT, FULL, false, "killed").orElseThrow().clean());
        assertFalse(measure(HIT, FULL, true, "gone").orElseThrow().clean());
    }

    @Test
    void shortTimesAndMinutes() {
        assertEquals("0.4s", KillTimes.format(400));
        assertEquals("3.4s", KillTimes.format(3400));
        assertEquals("12s", KillTimes.format(12000));
        assertEquals("1m 05s", KillTimes.format(65000));
        assertEquals("0.0s", KillTimes.format(0));
        assertEquals("0.0s", KillTimes.format(-1000));
    }
}
