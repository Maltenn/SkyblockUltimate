package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DropSizesTest {
    @Test
    void clampsAndOmitsVanillaSizes() {
        var sizes = DropSizes.normalize(Map.of(Rarity.COMMON, -1, Rarity.RARE, 100, Rarity.EPIC, 5000));
        assertEquals(Map.of(Rarity.COMMON, 25, Rarity.EPIC, 1600), sizes);
        assertThrows(UnsupportedOperationException.class, () -> sizes.put(Rarity.RARE, 120));
    }
}
