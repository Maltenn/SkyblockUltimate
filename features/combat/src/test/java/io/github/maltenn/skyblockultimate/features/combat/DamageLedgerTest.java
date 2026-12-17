package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.combat.DamageSplash.Splash;
import java.time.Instant;
import java.time.InstantSource;

class DamageLedgerTest {
    private Instant now = Instant.EPOCH;
    private final InstantSource clock = () -> now;

    @Test
    void countsFirstSightOnlyAndAgesOut() {
        var ledger = new DamageLedger();
        Splash hit = new Splash(1000, "", "");
        ledger.begin(clock.instant());
        assertFalse(ledger.count(9, hit, 9, 8, now));
        assertTrue(ledger.count(1, hit, 8, 8, now));
        assertEquals(200, ledger.dps(now).orElseThrow());
        now = now.plusSeconds(2);
        ledger.begin(clock.instant());
        assertFalse(ledger.count(1, hit, 0, 8, now));
        assertFalse(ledger.count(9, hit, 0, 8, now));
        assertEquals(500, ledger.dps(now).orElseThrow());
        assertEquals(-1, ledger.last());
        for (int id = 2; id <= 5; id++) {
            assertTrue(ledger.critPercent().isEmpty());
            ledger.count(id, new Splash(2000, "✧", ""), 1, 8, now);
        }
        assertEquals(80, ledger.critPercent().orElseThrow());
        assertEquals(2000, ledger.last());
        now = now.plusSeconds(3);
        ledger.begin(now);
        assertEquals(1600, ledger.dps(now).orElseThrow());
        assertEquals(4, ledger.hits());
        now = now.plusSeconds(2);
        ledger.begin(now);
        assertTrue(ledger.dps(now).isEmpty());
        assertEquals(2000, ledger.biggest());
        assertEquals(9000, ledger.total());
    }
}
