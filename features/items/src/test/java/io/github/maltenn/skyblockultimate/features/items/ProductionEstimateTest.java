package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

class ProductionEstimateTest {
    private MinionStorageReading reading(OptionalLong capacity) {
        return new MinionStorageReading("Cobblestone Minion", 5, Map.of("C", 64L, "B", 64L, "A", 1L),
                129, capacity, OptionalDouble.of(14));
    }

    @Test
    void cycleYieldAndPriceUseLargestStackThenId() {
        var output = ProductionEstimate.of(reading(OptionalLong.of(229)), 1.5, true,
                id -> OptionalDouble.of(id.equals("B") ? 4 : 1));
        assertEquals(128.57, output.actionsPerHour(), 0.01);
        assertEquals(output.actionsPerHour() * 3, output.itemsPerHour());
        assertEquals(100 / output.itemsPerHour(), output.hoursToFull().orElseThrow());
        assertEquals(output.itemsPerHour() * 4, output.coinsPerHour().orElseThrow());
    }

    @Test
    void secondDropsAreMeasuredFromTheStorage() {
        var stored = Map.of("ROTTEN_FLESH", 100L, "ENCHANTED_ROTTEN_FLESH", 1L, "CARROT_ITEM", 26L, "POTATO_ITEM", 13L);
        java.util.function.Function<String, OptionalDouble> flesh = id -> switch (id) {
            case "ROTTEN_FLESH" -> OptionalDouble.of(1);
            case "ENCHANTED_ROTTEN_FLESH" -> OptionalDouble.of(160);
            default -> OptionalDouble.empty();
        };
        var beside = ProductionEstimate.beside(stored, flesh);
        assertEquals(Map.of("CARROT_ITEM", 0.1, "POTATO_ITEM", 0.05), beside);
        assertTrue(ProductionEstimate.beside(Map.of("ROTTEN_FLESH", 20L, "CARROT_ITEM", 5L), flesh).isEmpty(), "too few to tell");
        var alone = new ProductionEstimate(100, 100, OptionalDouble.of(2.3), OptionalDouble.of(100), 100);
        var both = alone.with(beside, id -> OptionalDouble.of(2));
        assertEquals(115, both.itemsPerHour(), 1e-9);
        assertEquals(130, both.coinsPerHour().orElseThrow(), 1e-9);
        assertEquals(2, both.hoursToFull().orElseThrow(), 1e-9);
        assertEquals(alone, alone.with(Map.of(), id -> OptionalDouble.of(2)));
    }

    @Test
    void fullAndMissingInputs() {
        assertEquals(0, ProductionEstimate.of(reading(OptionalLong.of(129)), 1, false).hoursToFull().orElseThrow());
        var output = ProductionEstimate.of(reading(OptionalLong.empty()), 1, false);
        assertTrue(output.hoursToFull().isEmpty());
        assertTrue(output.coinsPerHour().isEmpty());
        assertTrue(ProductionEstimate.of(reading(OptionalLong.of(300)), 0, false).hoursToFull().isEmpty());
    }
}
