package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Prices.Refresh;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class BazaarFreshnessTest {
    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

    private BazaarFreshness.Display age(long seconds) {
        return BazaarFreshness.at(NOW.minusSeconds(seconds), null, NOW).display();
    }

    @Test void compactAgeAndWarning() {
        assertEquals("<1m", age(-10).chip());
        assertEquals("<1m", age(0).chip());
        assertEquals("<1m", age(59).chip());
        assertEquals("1m", age(60).chip());
        assertEquals(Tone.NEUTRAL, age(900).chipTone());
        assertEquals(Tone.WARNING, age(960).chipTone());
        assertEquals("1h", age(3600).chip());
        assertEquals("1d+", age(86401).chip());
        assertEquals("1d+", BazaarFreshness.at(Instant.EPOCH, null, NOW).display().chip());
    }

    private BazaarFreshness countdown(long seconds, boolean downloading, boolean failed) {
        return BazaarFreshness.at(null, new Refresh(NOW.plusSeconds(seconds), downloading, failed), NOW);
    }

    @Test void scheduleAndRetry() {
        assertEquals("1:40", countdown(100, false, false).display().row());
        assertEquals("0:05", countdown(5, false, false).display().row());
        assertEquals("Now", countdown(0, false, false).display().row());
        assertEquals(0L, countdown(-1, false, false).seconds());
        assertEquals("Now", countdown(10, true, true).display().row());
        assertNull(countdown(10, true, true).seconds());
        var retry = countdown(190, false, true);
        assertEquals("Retry 3:10", retry.display().row());
        assertEquals(Tone.WARNING, retry.display().rowTone());
        var unknown = BazaarFreshness.at(null, null, NOW);
        assertEquals("", unknown.display().chip());
        assertEquals("", unknown.display().row());
        assertNull(unknown.seconds());
        assertNull(unknown.minutes());
    }
}
