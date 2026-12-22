package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.GeckoModifiers.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ComboBar;
import java.util.*;
import org.junit.jupiter.api.Test;

class GeckoFightTest {
    private final GeckoFight fight = new GeckoFight();

    @Test
    void everyMixAndTheThirtySecondBoundary() {
        fight.bar(new ComboBar(3, 4, 5, 10), 3, 0);
        assertEquals(-1, fight.hits(null, 179));
        for (int mask = 0; mask < 128; mask++) {
            var mods = EnumSet.noneOf(GeckoModifiers.class);
            for (var mod : GeckoModifiers.values()) if ((mask & (1 << mod.ordinal())) != 0) mods.add(mod);
            int normal = (mask & 64) == 0 ? 6 : 5;
            assertEquals(normal, fight.hits(mods, 150));
            assertEquals(normal, fight.hits(mods, -1));
            assertEquals((mask & 4) == 0 ? normal : normal - 1, fight.hits(mods, 151));
        }
        for (int hits : List.of(8, 9, 2)) {
            fight.bar(new ComboBar(3, hits, 8, 10), 3, 0);
            assertEquals(hits == 2 ? 6 : 1, fight.hits(Set.of(CULMINATION, TIME_SLICED), 160));
        }
    }

    private boolean bar(int combo, int green) {
        return fight.bar(new ComboBar(combo, 2, green, 10), 3, 0);
    }

    @Test
    void onlyFallingColouredReadingsCanWarn() {
        assertFalse(bar(2, 3));
        assertTrue(bar(2, 2));
        assertFalse(bar(2, 2));
        assertFalse(bar(2, 1));
        assertFalse(bar(2, 3));
        assertTrue(bar(2, 2));
        assertFalse(bar(2, 0));
        assertFalse(bar(1, 10));
        assertFalse(bar(1, 3));
        assertFalse(bar(2, -1));
        assertEquals(-1, fight.percent());
        assertFalse(bar(2, 2));
    }

    @Test
    void revivalRequiresLowHealthAndOnlyHappensOnce() {
        var mods = Set.of(REVIVAL);
        assertFalse(fight.boss(1, 26, 0));
        assertEquals(276, fight.remaining(mods));
        assertFalse(fight.boss(1, 200, 1));
        assertFalse(fight.boss(1, 20, 2));
        assertFalse(fight.boss(1, 25, 3));
        assertTrue(fight.boss(1, 125, 4));
        assertEquals(125, fight.remaining(mods));
        assertEquals(500, fight.maximum(mods));
        assertFalse(fight.boss(1, 0, 5));
        assertFalse(fight.boss(2, 250, 6));
    }

    @Test
    void learnsFromReplacementEvenWithoutModifiers() {
        assertFalse(fight.boss(1, 10, 0));
        assertTrue(fight.boss(2, 70, 1));
        assertEquals(70, fight.remaining(null));
        assertEquals(500, fight.maximum(null));
    }
}
