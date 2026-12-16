package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FuelTest {
    private static Optional<Fuel> read(Map<String, Object> attributes, String... lore) {
        return Fuel.read(ItemReader.read(attributes, "Tool", List.of(lore), 1).orElseThrow(), true, true);
    }

    @Test
    void scaledLoreAndUpgradedCapacity() {
        Map<String, Object> drill = Map.of("id", "MITHRIL_DRILL_1");
        assertEquals(new Fuel(1234, 3000), read(drill, "Fuel: 1,234/3k").orElseThrow());
        assertEquals(new Fuel(750, 1500), read(drill, " Fuel: 0.75k / 1.5k ").orElseThrow());
        assertEquals(new Fuel(1234, 1500000), read(drill, "Fuel: 1234/1.5M").orElseThrow());
        assertEquals(new Fuel(120, 25000), read(Map.of("id", "X", "drill_fuel", "120"),
                "Fuel: 123/25,000").orElseThrow());
        assertEquals(new Fuel(0, 3000), read(Map.of("id", "X", "drill_fuel", -1),
                "Fuel: 0/3000").orElseThrow());
        assertEquals(new ItemBar(0, 0xFF0000), new Fuel(0, 3000).bar());
        assertEquals(new ItemBar(1, 0x00FF00), new Fuel(3001, 3000).bar());
    }

    @Test
    void invalidOrUnrelatedLoreIsIgnored() {
        for (String ratio : List.of("?", "1,23/3k", "1.2.3/5", "abc/300", "1/0", "-2/3", "1/2x",
                "1/3.2", "1/9999999999999999999999999999M", "1/2 extra")) {
            assertTrue(read(Map.of("id", "DRILL"), "Fuel: " + ratio).isEmpty(), ratio);
        }
        assertTrue(read(Map.of("id", "COAL"), "Fuel: 1/5").isEmpty());
        assertTrue(read(Map.of("id", "DRILL", "drill_fuel", 1.5)).isEmpty());
    }

    @Test
    void pickRequiresCounterAndUsesLoreCapacityWhenAvailable() {
        Map<String, Object> pick = Map.of("id", "PICKONIMBUS", "pickonimbus_durability", 500);
        assertEquals(new Fuel(500, 2000), read(pick).orElseThrow());
        assertEquals(new Fuel(500, 2500), read(pick, "Durability: 490/2,500").orElseThrow());
        assertEquals(new Fuel(500, 3000), read(pick, "Uses Remaining: 490/3k").orElseThrow());
        assertTrue(read(Map.of("id", "PICKONIMBUS"), "Durability: 500/2000").isEmpty());
    }
}
