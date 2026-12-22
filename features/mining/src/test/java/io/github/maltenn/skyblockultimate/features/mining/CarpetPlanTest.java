package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CarpetPlanTest {
    @Test
    void independentSwitches() {
        String red = "minecraft:red_carpet";
        assertEquals(Map.of("minecraft:gray_carpet", red), CarpetPlan.looks("mining_3", "red", true, false, false));
        assertEquals(Map.of("minecraft:light_blue_carpet", red),
                CarpetPlan.looks("mining_3", "red", false, true, false));
        assertEquals(Map.of("minecraft:light_gray_carpet", red),
                CarpetPlan.looks("mining_3", "red", false, false, true));
        assertTrue(CarpetPlan.looks("mining_3", "red", false, false, false).isEmpty());
    }

    @Test
    void bothNamesAndNoSelfPair() {
        for (String island : List.of("mining_3", "dwarven_mines")) {
            String target = "minecraft:light_blue_carpet";
            assertEquals(Map.of("minecraft:gray_carpet", target, "minecraft:light_gray_carpet", target),
                    CarpetPlan.looks(island, "light_blue", true, true, true));
        }
        for (String island : List.of("hub", "crystal_hollows", "mineshaft")) {
            assertTrue(CarpetPlan.looks(island, "red", true, true, true).isEmpty());
        }
    }
}
