package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ShulkerLooksTest {
    @Test
    void acceptsVanillaNamesAndDropsSelfPairs() {
        assertEquals(16, ShulkerLooks.DYES.stream().distinct().count());
        for (String dye : ShulkerLooks.DYES) {
            assertTrue(ShulkerLooks.normalize(Map.of(dye, dye)).isEmpty());
        }
        assertEquals(Map.of("light_blue", "light_gray"),
                ShulkerLooks.normalize(Map.of(" LIGHT_BLUE ", "Light_Gray", "green", "GREEN")));
        ShulkerLooks idle = dyes -> { throw new AssertionError(); };
        assertFalse(idle.available());
    }

    @Test
    void validatesBothSidesBeforeDroppingPairs() {
        for (String bad : new String[]{"", "  ", "lime_green", "off", "light blue"}) {
            assertThrows(IllegalArgumentException.class, () -> ShulkerLooks.normalize(Map.of(bad, "red")));
            assertThrows(IllegalArgumentException.class, () -> ShulkerLooks.normalize(Map.of("red", bad)));
            assertThrows(IllegalArgumentException.class, () -> ShulkerLooks.normalize(Map.of(bad, bad)));
        }
    }
}
