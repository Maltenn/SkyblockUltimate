package io.github.maltenn.skyblockultimate.features.garden;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class FeverLedgerTest {
    private final FeverLedger ledger = new FeverLedger();

    @Test void lateIdentificationAndCropSwitch() {
        ledger.broke("Wheat", 0);
        ledger.start(null, 60, 1000);
        assertEquals(1, ledger.count("Unknown"));
        ledger.broke("Melon", 2000);
        ledger.broke("Carrot", 3000);
        ledger.drop("Rare", "Slice", 48, 4000);
        assertEquals(57000, ledger.remainingMillis(4000));
        var end = ledger.end(5000);
        assertFalse(end.timeout());
        assertEquals(new FeverLedger.Fever("Melon", 1000, 5000, 2, Map.of("Slice", 48L)), end.fever());
        assertEquals(1, ledger.count("Melon"));
        assertEquals(0, ledger.count("Unknown"));
        assertEquals(1, ledger.outside("Wheat"));
        assertEquals(2, ledger.during());
        assertNull(ledger.end(6000));
    }

    @Test void timeoutAndLateDrop() {
        ledger.start("", 60, 0);
        assertNull(ledger.expire(62999));
        assertTrue(ledger.expire(63000).timeout());
        assertEquals(60000, ledger.elapsed(63000));
        ledger.drop("Rare", "Item", 5, 64000);
        assertEquals(5, ledger.unknownDrops().getFirst().amount());
        assertEquals("Unknown", ledger.unknownDrops().getFirst().crop());
        assertEquals(1L, ledger.tiers().get("Rare"));
    }

    @Test void replacementAndLeaving() {
        ledger.start("Wheat", 60, 0);
        assertEquals(5000, ledger.start("Melon", 30, 5000).fever().end());
        assertTrue(ledger.interrupt(7000).timeout());
        assertEquals(7000, ledger.elapsed(8000));
        assertFalse(ledger.active(8000));
        assertEquals(2, ledger.count());
    }

    @Test void aFeverSplitsAtAToolSwapButNotAtAStrayBlock() {
        ledger.start("Wheat", 60, 0);
        ledger.broke("Wheat", 1000);
        ledger.coins(500, 1500);
        ledger.broke("Carrot", 2000);
        ledger.broke("Wheat", 3000);
        assertEquals(1, ledger.shares(3000).size(), "one stray carrot");
        for (int i = 0; i < 3; i++) ledger.broke("Carrot", 20_000 + i * 100);
        ledger.coins(9000, 21_000);
        var shares = ledger.shares(30_000);
        assertEquals(new FeverLedger.Share("Carrot", 1, 4, 0, 10_000, 9000), shares.getFirst());
        assertEquals(new FeverLedger.Share("Wheat", 1, 2, 0, 20_000, 500), shares.getLast());
        var end = ledger.end(40_000);
        assertEquals(List.of("Wheat", "Carrot"), end.crops());
        assertEquals(1, ledger.count(), "one fever in all");
        assertEquals(40_000, ledger.shares(50_000).stream().mapToLong(FeverLedger.Share::millis).sum());
    }
}
