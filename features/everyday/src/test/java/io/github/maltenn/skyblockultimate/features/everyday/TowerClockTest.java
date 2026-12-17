package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static io.github.maltenn.skyblockultimate.features.everyday.TowerClock.HOUR;
import org.junit.jupiter.api.Test;

class TowerClockTest {
    private final TowerClock tower = new TowerClock();

    @Test
    void deadlinesAndWaste() {
        tower.read(new TowerPatterns.Reading(1, 3, 10L, 0L), 1000);
        assertEquals(1, tower.charges);
        assertEquals(3, tower.max);
        assertEquals(11000, tower.nextChargeAt);
        assertFalse(tower.advance(10999).charge());
        assertTrue(tower.advance(11000).charge());
        long full = 11000 + 8 * HOUR;
        assertEquals(full, tower.nextChargeAt);
        assertTrue(tower.advance(full).full());
        assertEquals(0, tower.nextChargeAt);
        tower.advance(full + 9 * HOUR);
        assertEquals(9 * HOUR, tower.wastedMillis);
        assertEquals(1, tower.wastedCharges);
        TowerClock restored = TowerClock.load(tower.save());
        assertEquals(tower.save(), restored.save());
        assertEquals(1, restored.wastedCharges);
        restored.advance(full + 16 * HOUR);
        assertEquals(2, restored.wastedCharges);
    }

    @Test
    void activationExpiryAndCorrection() {
        tower.read(new TowerPatterns.Reading(4, 4, null, 0L), 0);
        tower.activated(500);
        assertEquals(3, tower.charges);
        assertEquals(500 + 8 * HOUR, tower.nextChargeAt);
        assertEquals(500 + HOUR, tower.activeUntil);
        assertTrue(tower.advance(500 + HOUR).expired());
        assertFalse(tower.advance(501 + HOUR).expired());
        tower.read(new TowerPatterns.Reading(0, 3, 123L, 45L), 2 * HOUR);
        assertEquals(2 * HOUR + 123000, tower.nextChargeAt);
        assertEquals(2 * HOUR + 45000, tower.activeUntil);
        assertFalse(tower.advance(3 * HOUR).expired());
        assertEquals(1, tower.charges);
    }

    @Test
    void immediateExpiryOnlyFiresOnce() {
        tower.read(new TowerPatterns.Reading(2, 3, 3600L, 0L), 0);
        tower.activated(0);
        assertTrue(tower.expired(0).expired());
        assertFalse(tower.expired(0).expired());
    }

    @Test
    void catchesUpAcrossRestart() {
        tower.read(new TowerPatterns.Reading(1, 3, 3600L, null), 0);
        TowerClock restored = TowerClock.load(tower.save());
        assertTrue(restored.advance(20 * HOUR).full());
        assertEquals(3, restored.charges);
        assertEquals(11 * HOUR, restored.wastedMillis);
        assertEquals(1, restored.wastedCharges);
        assertFalse(TowerClock.load("broken").known());
    }
}
