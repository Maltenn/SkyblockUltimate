package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneMath.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PowerStoneMathTest {
    @Test void scaleAndCompare() {
        for (long mp : List.of(0L, 419L, 1263L))
            assertEquals(29.97 * Math.pow(Math.log(1 + 0.0019 * mp), 1.2), multiplier(mp), 1e-6);
        var list = PowerStoneReading.read(PowerStoneReadingTest.powers()).orElseThrow().powers();
        var a = list.getFirst();
        var b = list.get(1);
        var scaled = rescale(b, 419, 1263);
        assertEquals(b.unique(), scaled.unique());
        assertEquals(30 * multiplier(1263) / multiplier(419) + 2, amount(scaled, "strength"), 1e-6);
        assertTrue(diff(a, a).isEmpty());
        var changes = diff(b, a);
        assertEquals(16, changes.getFirst().delta());
        assertTrue(changes.get(1).unique());
        assertEquals(-3.35, changes.getLast().delta());
        assertEquals("strength", focus("auto", a));
        assertEquals(b, best(list, focus("auto", a), Set.of("bloody", "strong", "locked")).orElseThrow());
        assertEquals(a, best(list, "strength", Set.of("bloody", "locked")).orElseThrow());
        assertTrue(best(list, "strength", Set.of("locked")).isEmpty());
    }
}
