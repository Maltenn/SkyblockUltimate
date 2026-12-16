package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class SpeciesCounterTest {
    private final SpeciesCounter counter = new SpeciesCounter();
    private final Instant now = Instant.EPOCH;

    @Test
    void inlineCountsTwiceAndNeverStacks() {
        assertEquals(2, counter.count(now, true, true));
        counter.arm(now);
        assertEquals(2, counter.count(now, true, true));
        assertEquals(1, counter.count(now, false, true));
    }

    @Test
    void announcementPairsOnceThroughOneSecond() {
        counter.arm(now);
        assertEquals(2, counter.count(now.plusSeconds(1), false, true));
        assertEquals(1, counter.count(now.plusSeconds(1), false, true));
    }

    @Test
    void expiredAndBackwardsTimeDoNotPair() {
        counter.arm(now);
        assertEquals(1, counter.count(now.plusMillis(1500), false, true));
        counter.arm(now);
        assertEquals(1, counter.count(now.minusMillis(1), false, true));
    }

    @Test
    void disablingDoublesConsumesBothForms() {
        counter.arm(now);
        assertEquals(1, counter.count(now, false, false));
        assertEquals(1, counter.count(now, false, true));
        assertEquals(1, counter.count(now, true, false));
    }
}
