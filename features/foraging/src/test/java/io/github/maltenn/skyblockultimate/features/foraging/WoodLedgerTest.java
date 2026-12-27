package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WoodLedgerTest {
    private final WoodLedger ledger = new WoodLedger();

    private Map<String, Long> reading(int base, int enchanted) {
        var totals = new HashMap<String, Long>();
        Woods.byId("FIG_LOG").orElseThrow().add(totals, base);
        Woods.byId("ENCHANTED_FIG_LOG").orElseThrow().add(totals, enchanted);
        return ledger.inventory(totals, 0, false, false);
    }

    @Test
    void compactionAndDropsMoveBaseline() {
        ledger.configure(0, 60, 20);
        assertTrue(reading(64, 0).isEmpty());
        assertEquals(Map.of("fig", 64L), reading(128, 0));
        assertEquals(Map.of("fig", 32L), reading(160, 0));
        assertTrue(reading(0, 1).isEmpty());
        assertTrue(reading(159, 0).isEmpty());
        assertEquals(Map.of("fig", 6L), reading(5, 1));
    }

    @Test
    void guardedChangesStillMoveBaselineAndSacksCanBeLate() {
        reading(0, 0);
        assertTrue(reading(64, 0).isEmpty());
        ledger.xp(0);
        assertEquals(Map.of("fig", 1L), reading(65, 0));
        assertFalse(ledger.gate(20_000));
        assertTrue(ledger.sackGate(20_000));
        assertFalse(ledger.sackGate(30_001));
    }

    @Test
    void netByWoodBeforeFiltering() {
        var net = new HashMap<String, Long>();
        Woods.byName("Fig Log").orElseThrow().add(net, 320);
        Woods.byName("Enchanted Fig Log").orElseThrow().add(net, 2);
        Woods.byName("Fig Log").orElseThrow().add(net, -10);
        net.put("oak", -1L);
        assertEquals(Map.of("fig", 630L), ledger.sack(net, 0));
    }

    @Test
    void rollingMinuteAndIndependentPauses() {
        ledger.record("fig", 3, 0);
        ledger.record("oak", 2, 15_000);
        assertEquals(180, ledger.live("fig", 15_000).orElseThrow());
        assertEquals(300, ledger.liveTotal(15_000).orElseThrow());
        assertTrue(ledger.live("fig", 21_000).isEmpty());
        assertTrue(ledger.liveTotal(36_000).isEmpty());
        ledger.record("fig", 1, 60_000);
        assertEquals(180, ledger.liveTotal(60_000).orElseThrow());
    }

    private Map<String, Long> at(long now, long fig, boolean menu, boolean sacks) {
        return ledger.inventory(Map.of("fig", fig), now, menu, sacks);
    }

    @Test
    void logsThatOnlyMoveCountOnce() {
        ledger.configure(0, 60, 20);
        at(0, 0, false, false);
        assertEquals(Map.of("fig", 200L), at(1_000, 200, false, false));
        // A compactor takes 160 and gives one enchanted log a moment later.
        assertTrue(at(2_000, 40, false, false).isEmpty());
        assertTrue(at(2_100, 200, false, false).isEmpty());
        // Put into a sack by hand, then named by the sack message with 30 chopped ones.
        assertTrue(at(10_000, 0, true, true).isEmpty());
        assertEquals(Map.of("fig", 30L), ledger.sack(Map.of("fig", 230L), 0));
        assertEquals(Map.of("fig", 50L), ledger.sack(Map.of("fig", 50L), 0), "used up");
        // Sold in a shop: what the sack gets then is new.
        at(20_000, 100, false, false);
        at(21_000, 0, true, false);
        assertEquals(Map.of("fig", 60L), ledger.sack(Map.of("fig", 60L), 0));
    }
}
