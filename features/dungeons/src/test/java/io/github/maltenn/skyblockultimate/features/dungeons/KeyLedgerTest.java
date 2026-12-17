package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind.*;

import org.junit.jupiter.api.Test;

class KeyLedgerTest {
    private final KeyLedger ledger = new KeyLedger();

    @Test
    void pairedLinesCountOnceAndKeepPicker() {
        ledger.obtained(WITHER, "", 0);
        ledger.obtained(WITHER, "Player1", 900);
        assertEquals(1, ledger.witherKeys());
        assertEquals("Player1", ledger.lastPicker());
        ledger.obtained(WITHER, "Player2", 2000);
        ledger.obtained(WITHER, "", 2200);
        assertEquals("Player2", ledger.lastPicker());
        assertEquals(2, ledger.witherKeys());
        ledger.doorOpened(WITHER);
        assertEquals(1, ledger.witherKeys());
        ledger.doorOpened(WITHER);
        ledger.doorOpened(WITHER);
        assertEquals(0, ledger.witherKeys());
    }

    @Test
    void independentBloodAndReset() {
        ledger.obtained(WITHER, "Player1", 10);
        ledger.obtained(BLOOD, "Player2", 20);
        ledger.obtained(WITHER, "", 30);
        assertTrue(ledger.bloodKey());
        assertEquals(1, ledger.witherKeys());
        ledger.doorOpened(BLOOD);
        assertFalse(ledger.bloodKey());
        ledger.obtained(BLOOD, "Player1", 3000);
        ledger.reset();
        assertFalse(ledger.bloodKey());
        assertEquals(0, ledger.witherKeys());
        assertEquals("", ledger.lastPicker());
        ledger.obtained(BLOOD, "", 3001);
        assertTrue(ledger.bloodKey());
    }
}
