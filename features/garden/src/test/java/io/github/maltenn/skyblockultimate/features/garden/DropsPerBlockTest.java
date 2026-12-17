package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DropsPerBlockTest {
    @Test
    void pairsOnlyCompatibleReadings() {
        var drops = new DropsPerBlock();
        drops.counter("a", "Wheat", 1000, 10);
        drops.counter("a", "Wheat", 1150, 59);
        assertTrue(drops.ratio().isEmpty());
        drops.counter("a", "Wheat", 1312, 110);
        assertEquals(3.12, drops.ratio().orElseThrow());
        drops.counter("b", "Wheat", 2000, 200);
        assertTrue(drops.ratio().isEmpty());
        drops.counter("b", "Wheat", 1000, 300);
        assertTrue(drops.ratio().isEmpty());
        drops.block("Carrot");
        drops.counter("b", "Wheat", 1200, 400);
        assertTrue(drops.ratio().isEmpty());
    }
}
