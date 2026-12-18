package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BestiaryNumberTest {
    @Test
    void amountsAndTiers() {
        assertEquals(new BestiaryNumber.Amount(29614, true), BestiaryNumber.amount("29,614"));
        assertEquals(new BestiaryNumber.Amount(29600, false), BestiaryNumber.amount("29.6k"));
        assertEquals(1000000, BestiaryNumber.amount("1M").value());
        assertEquals(2100000000, BestiaryNumber.amount("2.1B").value());
        assertThrows(ArithmeticException.class, () -> BestiaryNumber.amount("99999999999999999999k"));
        assertEquals(320, BestiaryNumber.tier("CCCXX").orElseThrow());
        assertEquals(412, BestiaryNumber.tier("CDXII").orElseThrow());
        for (String s : new String[]{"IIX", "IC", "IIII", "9999999999999", ""}) {
            assertTrue(BestiaryNumber.tier(s).isEmpty());
        }
    }
}
