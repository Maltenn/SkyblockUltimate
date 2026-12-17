package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import io.github.maltenn.skyblockultimate.features.world.WarpPlanner.Rules;
import java.util.List;
import org.junit.jupiter.api.Test;

class WarpPlannerTest {
    private final Vec3 player = new Vec3(100.5, .5, .5);
    private final Vec3 target = new Vec3(.5, .5, .5);
    private final Rules rules = new Rules(true, 15, 50);
    private final Landing castle = new Landing("castle", "hub", 35, 100, 0, 1);
    private final Landing hub = new Landing("hub", "hub", 25, 0, 0, 1);

    @Test
    void usesUnroundedThresholdAndCostInBothMetrics() {
        var only = List.of(castle);
        var option = WarpPlanner.best(player, target, only, rules, null).orElseThrow();
        assertEquals(50, option.warpDistance());
        assertEquals(50, option.saving());
        assertTrue(WarpPlanner.best(player, target, only, new Rules(true, 16, 50), null).isEmpty());
        assertTrue(WarpPlanner.best(player, target, only, new Rules(false, 15, 50), null).isEmpty());
        assertFalse(WarpPlanner.best(player, target, List.of(), rules, null).isPresent());
    }

    @Test
    void tiesAreStableAndSwitchRequiresTenBlocks() {
        var museum = new Landing("museum", "hub", -25, 0, 0, 1);
        var options = List.of(museum, castle, hub);
        assertEquals("hub", WarpPlanner.best(player, target, options, rules, null).orElseThrow().id());
        assertEquals("hub", WarpPlanner.best(player, target, options, rules, "castle").orElseThrow().id());
        var close = new Landing("museum", "hub", 34, 0, 0, 1);
        assertEquals("museum", WarpPlanner.best(player, target, List.of(close, hub), rules, "museum")
                .orElseThrow().id());
    }
}
