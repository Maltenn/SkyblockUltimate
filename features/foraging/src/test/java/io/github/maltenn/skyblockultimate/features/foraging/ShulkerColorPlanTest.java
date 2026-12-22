package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.ShulkerColorPlan.plan;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ShulkerColorPlanTest {
    @Test
    void galateaOnlyChangesGreen() {
        for (String island : new String[]{"foraging_2", "galatea"}) {
            assertEquals(Map.of("green", "cyan"), plan(island, "cyan", "pink"));
            assertTrue(plan(island, "off", "pink").isEmpty());
            assertTrue(plan(island, "green", "pink").isEmpty());
        }
    }

    @Test
    void canyonDropsOnlyMatchingSource() {
        for (String island : new String[]{"foraging_3", "torrhus_canyon"}) {
            assertEquals(Map.of("yellow", "pink", "orange", "pink", "brown", "pink"),
                    plan(island, "cyan", "pink"));
            assertEquals(Map.of("yellow", "orange", "brown", "orange"), plan(island, "cyan", "orange"));
            assertTrue(plan(island, "cyan", "off").isEmpty());
        }
    }

    @Test
    void leavesSafariAndOtherIslandsAlone() {
        for (String island : new String[]{"hub", "safari", "lotus_atoll", ""}) {
            assertTrue(plan(island, "magenta", "magenta").isEmpty());
        }
    }
}
