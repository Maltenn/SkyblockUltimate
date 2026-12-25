package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.ShulkerColorPlan.plan;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ShulkerColorPlanTest {
    @Test
    void galateaOnlyChangesGreen() {
        for (String island : new String[]{"foraging_2", "galatea"}) {
            assertEquals(Map.of("green", "cyan"), plan(island, "cyan", "pink", "off"));
            assertTrue(plan(island, "off", "pink", "off").isEmpty());
            assertTrue(plan(island, "green", "pink", "off").isEmpty());
        }
    }

    @Test
    void canyonDropsOnlyMatchingSource() {
        for (String island : new String[]{"foraging_3", "torrhus_canyon"}) {
            assertEquals(Map.of("yellow", "pink", "orange", "pink", "brown", "pink"),
                    plan(island, "cyan", "pink", "off"));
            assertEquals(Map.of("yellow", "orange", "brown", "orange"), plan(island, "cyan", "orange", "off"));
            assertTrue(plan(island, "cyan", "off", "off").isEmpty());
        }
    }

    @Test
    void leavesSafariAndOtherIslandsAlone() {
        for (String island : new String[]{"hub", "safari", "lotus_atoll", ""}) {
            assertTrue(plan(island, "magenta", "magenta", "off").isEmpty());
        }
    }

    @Test
    void othersNeverTouchTheKnownKinds() {
        var dyes = plan("galatea", "off", "pink", "lime");
        assertEquals(14, dyes.size());
        assertFalse(dyes.containsKey("green"));
        assertEquals("lime", dyes.get("yellow"));
        assertEquals("pink", plan("torrhus_canyon", "cyan", "pink", "lime").get("brown"));
        assertTrue(plan("hub", "cyan", "pink", "lime").isEmpty());
    }
}
