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
    void fullAndMissingInputs() {
        assertEquals(0, ProductionEstimate.of(reading(OptionalLong.of(129)), 1, false).hoursToFull().orElseThrow());
        var output = ProductionEstimate.of(reading(OptionalLong.empty()), 1, false);
        assertTrue(output.hoursToFull().isEmpty());
        assertTrue(output.coinsPerHour().isEmpty());
        assertTrue(ProductionEstimate.of(reading(OptionalLong.of(300)), 0, false).hoursToFull().isEmpty());
    }
}
