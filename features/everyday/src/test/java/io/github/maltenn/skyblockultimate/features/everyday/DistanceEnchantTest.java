package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.DistanceEnchant.*;

import org.junit.jupiter.api.Test;

class DistanceEnchantTest {
    @Test
    void packagedRowsAndFallbackAgree() {
        var data = DistanceEnchant.parse(resource());
        assertEquals(new Rate(30, 20, 0.07, false), data.get(LEGION));
        assertEquals(new Rate(30, 10, 0.12, false), data.get(BOBBIN));
        assertEquals(data, load(resource().replace("0.12", "NaN")));
        assertEquals(data, load("bad"));
        assertEquals("ultimate_legion", LEGION.enchantId());
        assertEquals("ultimate_bobbin_time", BOBBIN.enchantId());
        assertEquals("minecraft:player", LEGION.bodyType());
        assertEquals("minecraft:fishing_bobber", BOBBIN.bodyType());
    }
}
