package io.github.maltenn.skyblockultimate.api.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Sounds.WornSource;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SoundsTest {
    @Test
    void normalisesAndFreezesIds() {
        var rule = new WornSource(Set.of(" HARP ", "minecraft:harp", "MOD:Note"), "ITEM", 1, true, false);
        assertEquals(Set.of("minecraft:harp", "mod:note"), rule.ids());
        assertThrows(UnsupportedOperationException.class, () -> rule.ids().clear());
        assertDoesNotThrow(() -> new WornSource(rule.ids(), "ITEM", 16, true, false));
    }

    @Test
    void rejectsBlanksAndInvalidRadii() {
        assertThrows(IllegalArgumentException.class, () -> new WornSource(Set.of(" "), "ITEM", 5, true, true));
        assertThrows(IllegalArgumentException.class, () -> new WornSource(Set.of("a"), " ", 5, true, true));
        for (double radius : new double[]{0.99, 16.01, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new WornSource(Set.of("a"), "ITEM", radius, true, true));
        }
    }
}
