package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChronoColorTest {
    @Test void exactMaterials() {
        assertEquals(10, ChronoColor.values().length);
        for (var color : ChronoColor.values()) {
            assertEquals(color, ChronoColor.of(color.iconId()).orElseThrow());
            assertTrue(ChronoColor.terracotta(color.iconId()));
            var glass = color.iconId().replace("terracotta", "stained_glass");
            assertEquals(color, ChronoColor.of(glass).orElseThrow());
            assertFalse(ChronoColor.terracotta(glass));
        }
        assertEquals("Light blue", ChronoColor.LIGHT_BLUE.label());
        for (var id : List.of("red_stained_glass_pane", "black_stained_glass", "clock")) {
            assertTrue(ChronoColor.of("minecraft:" + id).isEmpty());
        }
    }
}
