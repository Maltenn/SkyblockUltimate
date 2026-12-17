package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MotesLedgerTest {
    private final MotesLedger visit = new MotesLedger(0);

    @Test
    void fractionalBaselineAndRate() {
        visit.balance(120.5, 0);
        assertEquals(0, visit.earned());
        visit.balance(135, 200);
        visit.balance(130, 300);
        assertEquals(5, visit.spent());
        assertEquals(14.5, visit.earned());
        assertEquals(0, visit.perHour(59_999));
        assertEquals(870, visit.perHour(60_000));
    }

    @Test
    void lifetimeFindsSpendingInEitherOrderAndExpires() {
        visit.balance(100, 0);
        visit.lifetime(1000, 0);
        visit.lifetime(1040, 100);
        visit.balance(125, 200);
        assertEquals(15, visit.spent());
        visit.balance(120, 300);
        visit.lifetime(1050, 400);
        assertEquals(30, visit.spent());
        assertEquals(50, visit.earned());
        visit.balance(140, 11_000);
        visit.lifetime(1070, 11_001);
        assertEquals(70, visit.earned());
    }

    @Test
    void purchaseThenLaterTabFirstGainAndDelayedSale() {
        visit.balance(100, 0);
        visit.lifetime(1000, 0);
        visit.balance(80, 100);
        visit.lifetime(1010, 4000);
        visit.balance(90, 4100);
        assertEquals(20, visit.spent());
        visit.grubberOpen(true, 4200);
        visit.balance(140, 4300);
        visit.grubberOpen(false, 4400);
        visit.tick(15000);
        assertEquals(50, visit.sold());
        assertEquals(60, visit.earned());
    }

    @Test
    void salesGraceAndCappedOrb() {
        visit.balance(0, 0);
        visit.grubberOpen(true, 100);
        visit.balance(10, 120);
        visit.grubberOpen(false, 200);
        visit.balance(20, 3200);
        visit.orb(25, 3300);
        visit.balance(35, 3500);
        visit.balance(40, 3600);
        assertEquals(20, visit.sold());
        assertEquals(15, visit.orbs());
        assertEquals(5, visit.other());
    }

    @Test
    void missingBalanceResetsBaselineButQuietTimeDoesNot() {
        visit.balance(10, 0);
        visit.balance(20, 60_000);
        visit.missing(61_000);
        visit.balance(5000, 91_001);
        assertEquals(10, visit.earned());
        MotesLedger nextProfile = new MotesLedger(92_000);
        nextProfile.balance(10000, 93_000);
        assertEquals(0, nextProfile.earned());
    }
}
