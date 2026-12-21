package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.BottleCharge.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class BottleChargeTest {
    static SkyblockItem item(String id, String uuid, Long charge, String... lore) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), id, List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                charge == null ? Map.of() : Map.of("thunder_charge", charge));
    }

    private Reading lore(String line) {
        return read(item(THUNDER_EMPTY, null, 123L, line)).orElseThrow();
    }

    @Test
    void ids() {
        for (var type : BottleKind.values()) {
            assertEquals(type, kind(type.emptyId()).orElseThrow());
            assertEquals(type, kind(type.fullId()).orElseThrow());
            assertFalse(full(type.emptyId()));
            assertTrue(full(type.fullId()));
            var charged = read(item(type.fullId(), null, null)).orElseThrow();
            assertEquals("MAX", label(charged));
            assertEquals(100, charged.percent().orElseThrow());
        }
        for (String other : List.of("MOBY_DUCK", "THUNDER_FRAGMENT")) {
            assertTrue(kind(other).isEmpty());
            assertFalse(full(other));
            assertTrue(read(item(other, null, 99L)).isEmpty());
        }
    }

    @Test
    void percentages() {
        var charge = lore("Charge: 18,500/50,000");
        assertEquals(18500, charge.current().orElseThrow());
        assertEquals(50000, charge.max().orElseThrow());
        assertEquals(37, charge.percent().orElseThrow());
        assertEquals("37%", label(charge));
        assertEquals("4.2%", label(lore("Storm Charge: 42K/1m")));
        assertEquals("10%", label(lore("Charge: 0.1M/1M")));
        assertEquals("25%", label(lore("Thunder Charge: 12.5k/50k")));
        assertEquals("37%", label(lore("Charge: 1/10 (37%)")));
        assertEquals("4.2%", label(lore("Charge: 1 (4.2%)")));
        assertEquals(100, lore("Charge: 11/10").percent().orElseThrow());
    }

    @Test
    void unknownCapacity() {
        assertTrue(lore("Charge: 50").percent().isEmpty());
        assertTrue(lore("Charge: 1/0").percent().isEmpty());
        // Feesh ThunderBottleProgress.kt: thunder_charge against 50k / 500k / 5M.
        var storm = read(item(STORM_EMPTY, null, 18500L)).orElseThrow();
        assertEquals(500_000, storm.max().orElseThrow());
        assertEquals("3.7%", label(storm));
        assertEquals("50%", label(read(item(THUNDER_EMPTY, null, 25_000L)).orElseThrow()));
        assertEquals("0.1%", label(read(item(HURRICANE_EMPTY, null, 5_000L)).orElseThrow()));
        assertEquals("", label(read(item(STORM_EMPTY, null, null)).orElseThrow()));
    }

    @Test
    void mixedInventory() {
        var counts = count(Map.of(0, item(STORM_EMPTY, null, null, "Charge: 5/10"),
                1, item(STORM_EMPTY, null, null, "Charge: 1/10"), 2, item(STORM, null, null),
                3, item(HURRICANE, null, null), 4, item("OTHER", null, null)));
        assertEquals(Map.of(BottleKind.STORM, new Counts(2, 1, OptionalDouble.of(50)),
                BottleKind.HURRICANE, new Counts(0, 1, OptionalDouble.empty())), counts);
    }
}
