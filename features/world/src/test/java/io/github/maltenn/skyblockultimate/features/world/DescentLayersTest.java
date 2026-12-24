package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DescentLayersTest {
    @Test
    void followsKnownAreasOnly() {
        var layers = new DescentLayers();
        var names = List.of("Lapis Quarry", "Redstone Caverns", "Slimehill", "Diamond Reserve");
        for (int i = 0; i < names.size(); i++) {
            layers.update(names.get(i));
            for (String inside : List.of("Enchanted Cultgrounds", "Piglin's Den", "Slimehold", "Hidden Caverns", "", "Gunpowder Mines"))
                assertFalse(layers.update(inside), inside);
            assertEquals(names.get(i), layers.area());
            assertEquals(i + 1, layers.number());
            assertEquals(i == 3 ? "" : names.get(i + 1), layers.next());
        }
        assertTrue(layers.bottom());
    }
}
