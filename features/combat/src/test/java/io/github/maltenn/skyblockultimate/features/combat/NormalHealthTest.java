package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class NormalHealthTest {
    private final NormalHealth normal = new NormalHealth();
    private final OptionalInt level = OptionalInt.of(90);

    @Test
    void smallestMaximumByLevelWithRounding() {
        normal.observe("Zombie", level, 2000);
        normal.observe("Zombie", level, 1000);
        normal.observe("Zombie", level, 3000);
        for (int factor : new int[] {3, 4, 12}) {
            assertEquals(factor, normal.ratio("Zombie", level, factor * 990).orElseThrow());
            assertEquals(factor, normal.ratio("Zombie", level, factor * 1010).orElseThrow());
            assertTrue(normal.ratio("Zombie", level, factor * 1011).isEmpty());
        }
        assertTrue(normal.ratio("Zombie", level, 3500).isEmpty());
        assertTrue(normal.ratio("Zombie", OptionalInt.of(1), 3000).isEmpty());
        normal.observe("Zombie", OptionalInt.empty(), 1000);
        assertTrue(normal.ratio("Zombie", OptionalInt.empty(), 4000).isEmpty());
    }

    @Test
    void sameFamilyAfterIslandChangeStartsWithoutAnEstimate() {
        normal.observe("Zombie", level, 100);
        assertEquals(4, normal.ratio("Zombie", level, 400).orElseThrow());
        normal.clear();
        assertTrue(normal.ratio("Zombie", level, 400).isEmpty());
        normal.observe("Zombie", level, 400);
        assertEquals(3, normal.ratio("Zombie", level, 1200).orElseThrow());
    }

    @Test
    void insertionOrderAndClear() {
        for (int i = 0; i <= 512; i++) {
            normal.observe("Mob" + i, level, 100);
        }
        assertTrue(normal.ratio("Mob0", level, 400).isEmpty());
        assertFalse(normal.ratio("Mob1", level, 400).isEmpty());
        normal.clear();
        assertTrue(normal.ratio("Mob1", level, 400).isEmpty());
    }
}
