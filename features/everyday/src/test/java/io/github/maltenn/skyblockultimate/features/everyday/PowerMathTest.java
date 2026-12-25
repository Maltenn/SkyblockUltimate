package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import org.junit.jupiter.api.Test;

class PowerMathTest {
    @Test
    void boundaries() {
        for (int[] sample : new int[][] {{0, 0, 10}, {9, 0, 1}, {10, 1, 10}, {1263, 126, 7}}) {
            assertEquals(sample[1], PowerMath.tuningPoints(sample[0]));
            assertEquals(sample[2], PowerMath.toNextPoint(sample[0]));
        }
    }

    @Test
    void multiplier() {
        double previous = -1;
        for (int mp : new int[] {0, 1, 10, 419, 1263, 2000}) {
            double actual = PowerMath.multiplier(mp);
            assertEquals(29.97 * Math.pow(Math.log(1 + 0.0019 * mp), 1.2), actual, 1e-10);
            assertTrue(actual > previous);
            previous = actual;
        }
    }

    @Test
    void displayedRarityAlreadyIncludesRecomb() {
        int[] expected = {3, 5, 8, 12, 16, 22, 0, 0, 0, 0, 0};
        for (Rarity rarity : Rarity.values()) {
            assertEquals(expected[rarity.ordinal()], PowerMath.mpFor(rarity, false));
            assertEquals(expected[rarity.ordinal()], PowerMath.mpFor(rarity, true));
        }
        assertEquals(0, PowerMath.gain(Rarity.SPECIAL));
        assertEquals(0, PowerMath.gain(Rarity.MYTHIC));
    }
}
