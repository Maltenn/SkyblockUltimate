package io.github.maltenn.skyblockultimate.api.price;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SaleFeesTest {
    @Test
    void takesWhatTheTwoMarketsKeep() {
        var usual = new SaleFees(true, .0125, .01);
        assertEquals(987_500, usual.afterBazaar(1_000_000), 1e-6);
        assertEquals(579_000_000, usual.afterBin(600_000_000), 1e-3);
        assertEquals(1_000_000, SaleFees.NONE.afterBazaar(1_000_000));
        assertEquals(600_000_000, SaleFees.NONE.afterBin(600_000_000));
    }
}
