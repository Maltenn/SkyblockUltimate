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
        assertEquals("Just now", age(-10).chip());
        assertEquals("Just now", age(0).chip());
        assertEquals("Just now", age(59).chip());
        assertEquals("1m ago", age(60).chip());
        assertEquals(Tone.NEUTRAL, age(900).chipTone());
        assertEquals(Tone.WARNING, age(960).chipTone());
        assertEquals("1h ago", age(3600).chip());
        assertEquals("Over 1d ago", age(86401).chip());
        assertEquals("Over 1d ago", BazaarFreshness.at(Instant.EPOCH, null, NOW).display().chip());
    }

    private BazaarFreshness countdown(long seconds, boolean downloading, boolean failed) {
        return BazaarFreshness.at(null, new Refresh(NOW.plusSeconds(seconds), downloading, failed), NOW);
    }

    @Test void scheduleAndRetry() {
        assertEquals("in 1m 40s", countdown(100, false, false).display().row());
        assertEquals("in 5s", countdown(5, false, false).display().row());
        assertEquals("now", countdown(0, false, false).display().row());
        assertEquals(0L, countdown(-1, false, false).seconds());
        assertEquals("now", countdown(10, true, true).display().row());
        assertNull(countdown(10, true, true).seconds());
        var retry = countdown(190, false, true);
        assertEquals("retry in 3m 10s", retry.display().row());
        assertEquals(Tone.WARNING, retry.display().rowTone());
        var unknown = BazaarFreshness.at(null, null, NOW);
        assertEquals("", unknown.display().chip());
        assertEquals("", unknown.display().row());
        assertNull(unknown.seconds());
        assertNull(unknown.minutes());
    }
}
