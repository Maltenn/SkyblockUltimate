package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DescentLayersTest {
    @Test
    void followsKnownAreasOnly() {
        var layers = new DescentLayers();
        var names = List.of("Gunpowder Mines", "Lapis Quarry", "Pigmen's Den",
                "Slimehill", "Diamond Reserve", "Obsidian Sanctuary");
        for (int i = 0; i < names.size(); i++) {
            layers.update(names.get(i));
            assertFalse(layers.update("Side area"));
            assertEquals(names.get(i), layers.area());
            assertEquals(i, layers.index());
            assertEquals(i == 5 ? "" : names.get(i + 1), layers.next());
        }
        assertTrue(layers.bottom());
    }
}
