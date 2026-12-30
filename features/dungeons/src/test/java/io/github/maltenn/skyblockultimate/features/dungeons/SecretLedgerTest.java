package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SecretLedgerTest {
    private final SecretLedger ledger = new SecretLedger();

    @BeforeEach
    void baseline() {
        assertTrue(ledger.team(12, 0).isEmpty());
        assertEquals(0, ledger.mine());
        assertEquals(0, ledger.others());
    }

    @Test
    void splitAndFall() {
        ledger.evidence("click_chest", 50);
        assertEquals(List.of(new SecretLedger.Addition(13, true, "click_chest"),
                new SecretLedger.Addition(14, false, "unknown")), ledger.team(14, 3050));
        assertTrue(ledger.team(10, 3100).isEmpty());
        assertEquals(10, ledger.team());
        assertEquals(1, ledger.mine());
        assertEquals(1, ledger.others());
    }

    /** Marc's solo run of 2026-12-29: 7 secrets, all counted for somebody else. */
    @Test
    void aloneEverySecretIsYours() {
        ledger.alone(true);
        assertTrue(ledger.team(14, 5000).stream().allMatch(SecretLedger.Addition::mine));
        assertEquals(2, ledger.mine());
        assertEquals(0, ledger.others());
    }

    @Test
    void oldestFirstAndExpire() {
        ledger.evidence("a", 100);
        ledger.evidence("b", 200);
        assertEquals("a", ledger.team(13, 300).getFirst().kind());
        assertEquals("b", ledger.team(14, 3200).getFirst().kind());
        ledger.evidence("bat", 3300);
        assertFalse(ledger.team(15, 6301).getFirst().mine());
        assertEquals(2, ledger.mine());
        assertEquals(1, ledger.others());
    }

    @Test
    void cancelOnlyNewestChest() {
        ledger.evidence("chest", 10);
        ledger.evidence("trapped", 20);
        ledger.evidence("bat", 30);
        ledger.cancelLatest("chest", "trapped");
        assertEquals(List.of("chest", "bat", "unknown"),
                ledger.team(15, 40).stream().map(SecretLedger.Addition::kind).toList());
    }

    @Test
    void boundedAndSettled() {
        for (int i = 0; i < 17; i++) ledger.evidence("bat", i);
        ledger.team(29, 30);
        assertEquals(16, ledger.mine());
        assertEquals("estimate", ledger.source());
        ledger.settle(31);
        // The tab list was two behind.
        assertEquals(31, ledger.mine());
        assertEquals(31, ledger.team());
        assertEquals(0, ledger.others());
        assertEquals(15, ledger.error());
        assertEquals("hypixel", ledger.source());
    }
}
