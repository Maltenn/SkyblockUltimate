package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.JADE;
import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.RUBY;

import java.util.Map;
import org.junit.jupiter.api.Test;

class GemLedgerTest {
    private final GemLedger ledger = new GemLedger();

    @Test
    void baselineCraftDropAndDeposit() {
        ledger.mining(0);
        assertTrue(ledger.inventory(Map.of(RUBY, 160L), 0).isEmpty());
        assertTrue(ledger.inventory(Map.of(RUBY, 160L), Map.of(RUBY, 2L), 1).isEmpty());
        assertTrue(ledger.inventory(Map.of(), 2).isEmpty());
        assertTrue(ledger.sack(Map.of(RUBY, 160L), 3).isEmpty());
        assertEquals(Map.of(JADE, 20L), ledger.inventory(Map.of(JADE, 20L), 4));
        assertTrue(ledger.inventory(Map.of(), 5).isEmpty());
        assertEquals(1200.0, ledger.live(6).get(JADE));
    }

    @Test
    void withdrawalsInBothOrdersAndExpiry() {
        ledger.configure(0, 60, 30);
        ledger.inventory(Map.of(), 0);
        assertEquals(Map.of(RUBY, 8L), ledger.inventory(Map.of(RUBY, 8L), 1));
        assertEquals(Map.of(RUBY, -8L), ledger.sack(Map.of(RUBY, -8L), 1000));
        assertEquals(0.0, ledger.live(1001).get(RUBY));
        assertTrue(ledger.sack(Map.of(JADE, -15L), 2000).isEmpty());
        assertTrue(ledger.inventory(Map.of(RUBY, 8L, JADE, 15L), 3000).isEmpty());
        assertEquals(Map.of(JADE, 1L), ledger.inventory(Map.of(JADE, 16L), 4000));
        assertTrue(ledger.sack(Map.of(JADE, -3L), 64001).isEmpty());
        assertEquals(Map.of(RUBY, 8L), ledger.sack(Map.of(RUBY, 8L), 64002));
    }

    @Test
    void gateLiveAndPause() {
        assertTrue(ledger.sack(Map.of(JADE, 2L), 0).isEmpty());
        ledger.tool(true, 2);
        ledger.tool(false, 500);
        assertEquals(Map.of(JADE, 2L), ledger.sack(Map.of(JADE, 2L), 45500));
        assertEquals(120.0, ledger.live(45501).get(JADE));
        assertFalse(ledger.paused(75500));
        assertTrue(ledger.paused(75501));
        assertTrue(ledger.sack(Map.of(JADE, 3L), 90501).isEmpty());
        ledger.mining(105500);
        assertTrue(ledger.live(105500).isEmpty());
    }

    @Test
    void onlySameGemFlawedCanMatchWithinOneMinute() {
        ledger.pristine(RUBY, 3, 0);
        ledger.sack(Map.of(RUBY, 80L, JADE, 80L), Map.of(JADE, 1L), 1);
        ledger.sack(Map.of(RUBY, 160L), Map.of(RUBY, 2L), 2);
        assertEquals(0, ledger.missed(60000));
        assertEquals(1, ledger.missed(60001));
        assertEquals(0, ledger.missed(60002));
    }
}
