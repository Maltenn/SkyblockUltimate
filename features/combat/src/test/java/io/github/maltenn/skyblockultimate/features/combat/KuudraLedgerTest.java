package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class KuudraLedgerTest {
    @Test
    void historyAndMeasuredRate() {
        var ledger = new KuudraLedger();
        assertNull(ledger.perHour(1000));
        ledger.claim(KeyTier.HOT, -10, 50);
        assertNull(ledger.perHour(649));
        assertEquals(-60L, ledger.perHour(650));
        ledger.claim(KeyTier.HOT, -30, 110);
        assertEquals(-2400L, ledger.perHour(110));
        ledger.claim(KeyTier.BASIC, 70, 170);
        assertEquals(30, ledger.session);
        var saved = KuudraLedger.decode(ledger.encode());
        assertEquals(ledger.encode(), saved.encode());
        assertEquals(new KuudraLedger.Stats(2, -40, -10), saved.stats(KeyTier.HOT));
        assertEquals(30, saved.total());
        assertEquals(0, saved.runs);
        assertTrue(KuudraLedger.decode("bad").empty());
        assertTrue(KuudraLedger.decode(ledger.encode() + "\nHOT\n1").empty());
    }
}
