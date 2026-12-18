package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PestLedgerTest {
    private final PestLedger ledger = new PestLedger();

    @Test void distinctItemsShareOneKill() {
        for (int i = 0; i < 6; i++) assertEquals(i == 0, ledger.loot("Field Mouse", "item" + i, 1, i * 40).newKill());
        for (int i = 0; i < 3; i++) assertEquals(i == 0, ledger.loot("Lunar Moth", "flower" + i, 1, 250 + i).newKill());
        assertTrue(ledger.loot("Beetle", "Crop", 1, 300).newKill());
        assertFalse(ledger.loot("Beetle", "Overclocker 3000", 1, 400).newKill());
    }

    @Test void repeatedItemOrTimeoutStartsAnotherKill() {
        assertTrue(ledger.loot("Locust", "Enchanted Potato", 7, 0).newKill());
        assertTrue(ledger.loot("Locust", "Enchanted Potato", 1, 50).newKill());
        assertTrue(ledger.loot("Locust", "Other", 1, 1150).newKill());
        assertEquals("field_mouse", PestLedger.pestId("Field Mouse"));
        assertEquals("unknown", PestLedger.pestId("Gnome"));
    }

    @Test void eitherOrderAndExpiry() {
        assertTrue(ledger.rare("First", 0).isEmpty());
        ledger.loot("Fly", "Crop", 1, 500);
        assertEquals("First", ledger.claim("fly", 500).getFirst().item());
        assertEquals("fly", ledger.rare("Second", 1500).orElseThrow());
        assertTrue(ledger.rare("Late", 4000).isEmpty());
        assertTrue(ledger.expire(7000).isEmpty());
        assertEquals("Late", ledger.expire(7001).getFirst().item());
        assertTrue(ledger.expire(8000).isEmpty());
    }
}
