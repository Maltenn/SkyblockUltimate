package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DragonWeightTest {
    @Test void bandsAndShare() {
        long[] expected = {300,250,200,125,110,100,100,100,90,90,80,80};
        for (int i = 1; i <= 26; i++) assertEquals(i <= 12 ? expected[i-1] : 70, DragonWeight.base(i, 1));
        assertEquals(10, DragonWeight.base(1, .9));
        assertEquals(433, DragonWeight.of(3, 2, 3198068, 9659033).total());
        assertEquals(13, DragonWeight.of(2, 0, 1, 8).share());
        assertEquals(400, DragonWeight.of(1, 0, 10, 0).total());
        assertEquals(210, DragonWeight.of(0, 2, 10, 0).total());
        assertTrue(DragonWeight.of(2, 0, 10, 0).minimum());
    }

    @Test void gatesAndLeftovers() {
        var w = DragonWeight.of(1, 1, 10, 10);
        for (var k : DragonKind.values()) {
            var ids = w.qualified(k).stream().map(DragonWeight.Gate::id).toList();
            assertEquals(k == DragonKind.UNSTABLE, ids.contains("DRAGON_NEST_TRAVEL_SCROLL"));
            assertEquals(k == DragonKind.SUPERIOR, ids.contains("DRAGON_HORN"));
            assertEquals(k != DragonKind.SUPERIOR, ids.contains("ASPECT_OF_THE_DRAGON"));
            assertEquals(k == DragonKind.YOUNG, ids.contains("DRAGON_SCALE"));
            assertTrue(ids.contains("ENDER_DRAGON;4"));
        }
        // 0.27.3: the Legendary pet asks for 500. Power VII only comes from a Superior.
        var close = DragonWeight.of(1, 1, 99, 100);
        assertEquals(499, close.total());
        for (var k : DragonKind.values()) {
            var ids = close.qualified(k).stream().map(DragonWeight.Gate::id).toList();
            assertFalse(ids.contains("ENDER_DRAGON;4"));
            assertTrue(ids.contains("ENDER_DRAGON;3"));
            assertEquals(k == DragonKind.SUPERIOR, ids.contains("ENCHANTMENT_POWER_7"));
        }
        assertEquals(new DragonWeight.Left(22,1,0), w.leftover(0));
        assertEquals(new DragonWeight.Left(2,0,2), w.leftover(446));
        assertTrue(DragonWeight.of(3,0,89,100).qualified(DragonKind.OLD).isEmpty());
    }

    /** The table in docs/game/guides/dragons-and-the-end.md, How many eyes to place. */
    @Test void eyesThatAreEnough() {
        long[][] table = {{1, 0, 0, 1, 1, 1}, {2, 1, 2, 2, 2, 3}, {3, 1, 2, 3, 3, 3}, {4, 2, 3, 3, 4, 4}, {5, 2, 3, 3, 4, 4},
                {8, 2, 3, 4, 4, 4}, {10, 2, 3, 4, 4, 5}, {13, 3, 3, 4, 4, 5}};
        int[] gates = {290, 360, 410, 449, 500};
        for (long[] row : table) {
            for (int i = 0; i < gates.length; i++) assertEquals(row[i + 1], DragonWeight.eyesFor(gates[i], row[0]), row[0] + "/" + gates[i]);
        }
    }
}
