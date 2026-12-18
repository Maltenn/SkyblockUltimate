package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoomPhaseTest {
    private final BoomPhase phase = new BoomPhase();

    @Test
    void twoMissesConfirmFirstAbsenceAndReturnCancelsOneMiss() {
        phase.read(0, false);
        assertEquals(new BoomPhase.Started(1, 30), phase.read(30000, true).orElseThrow());
        assertTrue(phase.read(30400, false).isEmpty());
        assertTrue(phase.read(30600, true).isEmpty());
        assertEquals(4.4, phase.left(30600, 5));
        assertEquals(0, phase.left(36000, 5));
        assertTrue(phase.read(36000, true).isEmpty());
        assertTrue(phase.read(36200, false).isEmpty());
        assertEquals(new BoomPhase.Ended(6.2, true), phase.read(36400, false).orElseThrow());
        assertTrue(phase.read(90000, false).isEmpty());
        assertEquals(new BoomPhase.Started(2, 60), phase.read(90000, true).orElseThrow());
    }

    @Test
    void partialAndShortChargesAreRawOnly() {
        phase.read(0, true);
        phase.read(4000, false);
        assertEquals(new BoomPhase.Ended(4, false), phase.read(4200, false).orElseThrow());
        phase.read(4400, true);
        phase.read(4600, false);
        assertEquals(new BoomPhase.Ended(.2, false), phase.read(4800, false).orElseThrow());
    }

    @Test
    void missingBossInvalidatesBothEdgesAndExpiresAtTwoSeconds() {
        phase.read(0, false);
        phase.missing(100);
        assertEquals(new BoomPhase.Started(1, .2), phase.read(200, true).orElseThrow());
        phase.read(2200, false);
        assertEquals(new BoomPhase.Ended(2, false), phase.read(2400, false).orElseThrow());
        phase.read(2600, true);
        phase.missing(3000);
        phase.read(3200, true);
        phase.read(4600, false);
        assertEquals(new BoomPhase.Ended(2, false), phase.read(4800, false).orElseThrow());
        phase.read(5000, true);
        phase.missing(6000);
        phase.missing(6200);
        assertFalse(phase.expired(7999));
        assertTrue(phase.expired(8000));
        assertEquals(new BoomPhase.Ended(1, false), phase.gone(8000).orElseThrow());
        assertTrue(phase.gone(8000).isEmpty());
    }

    @Test
    void interruptedChargeNeverTrains() {
        phase.read(0, false);
        phase.read(200, true);
        assertEquals(new BoomPhase.Ended(3, false), phase.gone(3200).orElseThrow());
    }
}
