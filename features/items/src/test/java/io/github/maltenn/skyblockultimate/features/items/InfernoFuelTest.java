package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;

class InfernoFuelTest {
    @Test void allFifteenAndFallback() {
        var grades = List.of("FUEL", "HEAVY", "HYPERGOLIC");
        var items = List.of("BLAZE_ROD", "CRUDE_GABAGOOL", "GLOWSTONE_DUST", "MAGMA_CREAM", "NETHER_STALK");
        for (int g = 0; g < grades.size(); g++) {
            for (int i = 0; i < items.size(); i++) {
                String key = "INFERNO_" + grades.get(g) + "_" + items.get(i);
                var fuel = InfernoFuel.read(new MenuItem(19, "head", Optional.of(key), 1, "Fuel", List.of()));
                assertEquals(key, fuel.id());
                assertEquals(10 + g * 5, fuel.speed());
                var lore = List.of(InfernoPatterns.SPEED.examples().get(g), InfernoPatterns.SPECIALTY.examples().get(i));
                assertEquals(fuel, InfernoFuel.read(new MenuItem(19, "head", Optional.empty(), 1,
                        "Inferno Minion Fuel", lore)));
                assertNull(InfernoFuel.read(new MenuItem(19, "head", Optional.of("ENCHANTED_LAVA_BUCKET"),
                        1, "Inferno Minion Fuel", lore)));
                assertNull(InfernoFuel.read(new MenuItem(19, "head", Optional.empty(), 1, "Other", lore)));
            }
        }
        assertNull(InfernoFuel.read(null));
    }
}
