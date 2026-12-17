package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HeadPressureTest {
    @Test
    void estimates() {
        long[] totals = {0, 800, 3200, 9600, 25600, 64000};
        for (int n = 0; n < totals.length; n++) {
            assertEquals(totals[n], HeadPressure.dps(3, n).orElseThrow());
            assertEquals(totals[n] * 5 / 2, HeadPressure.dps(4, n).orElseThrow());
        }
        assertEquals(Long.MAX_VALUE, HeadPressure.dps(4, Integer.MAX_VALUE).orElseThrow());
        assertEquals(32, HeadPressure.percent(3200, 10000));
        assertEquals(0, HeadPressure.percent(3200, 0));
    }

    @Test
    void tiers() {
        assertEquals(3, HeadPressure.tier("Voidgloom Seraph III").orElseThrow());
        assertEquals(4, HeadPressure.tier("voidgloom seraph iv ").orElseThrow());
        for (String name : new String[]{null, "", "IV", "Other III", "Voidgloom Seraph I",
                "Voidgloom Seraph II", "Voidgloom Seraph VIII", "Voidgloom Seraph IV!"}) {
            assertTrue(HeadPressure.tier(name).isEmpty());
        }
        for (int tier : new int[]{0, 1, 2, 5}) assertTrue(HeadPressure.dps(tier, 1).isEmpty());
    }
}
