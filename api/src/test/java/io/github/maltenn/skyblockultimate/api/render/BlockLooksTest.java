package io.github.maltenn.skyblockultimate.api.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BlockLooksTest {
    @Test
    void normalizesBothSidesAndDropsSelfPairs() {
        assertEquals(Map.of("minecraft:gray_carpet", "other:lime_carpet"),
                BlockLooks.normalize(Map.of(" Gray_Carpet ", "OTHER:Lime_Carpet ",
                        "red_carpet", "Minecraft:red_carpet")));
    }

    @Test
    void rejectsBlankIds() {
        assertThrows(IllegalArgumentException.class, () -> BlockLooks.normalize(Map.of(" ", "red_carpet")));
        assertThrows(IllegalArgumentException.class, () -> BlockLooks.normalize(Map.of("gray_carpet", "")));
    }
}
