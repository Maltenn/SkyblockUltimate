package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class InfernoEstimateTest {
    private final InfernoFuel blaze = InfernoTable.fuel("INFERNO_HYPERGOLIC_BLAZE_ROD");

    private InfernoEstimate daily(InfernoFuel fuel, int tier, double seconds) {
        return InfernoEstimate.daily(fuel, tier, seconds, false, 1, 100, key -> 2);
    }

    @Test void noDoubleSpeedAndSeparateRareDrops() {
        var day = daily(blaze, 11, 250);
        assertEquals(day, daily(blaze, 11, 12.5));
        assertEquals(3456, day.harvests());
        assertEquals(2764.8, day.specialtyLow());
        assertEquals(691.2, day.regular());
        assertEquals(6812, day.low());
        assertEquals(25.4, day.rare().chili(), 0.05);
        assertEquals(0.58, day.rare().vertex(), 0.01);
        assertEquals(1, day.rare().ceramics());
        assertEquals(3456.0 / 458182, day.rare().reaperLow());
        assertEquals(day.rare().apexLow(), daily(blaze, 10, 250).rare().apexLow());
        assertEquals(day.rare().apexLow(), daily(blaze, 9, 250).rare().apexLow() * 2);
    }

    @Test void rangesAndGrades() {
        for (String grade : List.of("FUEL", "HEAVY", "HYPERGOLIC")) {
            var day = daily(InfernoTable.fuel("INFERNO_" + grade + "_NETHER_STALK"), 11, 12.5);
            assertEquals(2764.8 * 3, day.specialtyLow());
            assertEquals(2764.8 * 7, day.specialtyHigh());
            assertEquals(grade.equals("HYPERGOLIC"), day.rare() != null);
            assertTrue(day.high() > day.low());
        }
    }

    @Test void missingInputs() {
        assertNull(daily(blaze, 0, 250));
        assertNull(daily(blaze, 1, 0));
        assertNull(InfernoEstimate.daily(blaze, 11, 250, true, 1, 1, key -> 1));
        assertNull(InfernoEstimate.daily(blaze, 11, 250, false, 1, 1, key -> 0));
        assertNull(InfernoEstimate.daily(blaze, 11, 250, false, 1, 0, key -> 1));
    }
}
