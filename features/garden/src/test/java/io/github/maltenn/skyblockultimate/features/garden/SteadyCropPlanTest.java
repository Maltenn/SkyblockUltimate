package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SteadyCropPlanTest {
    @Test
    void independentSwitchesAndGardenOnly() {
        var flowers = new Rule(Set.of("sunflower", "rose_bush"), Set.of());
        var crops = new Rule(Set.of(), Set.of("wheat", "carrots", "potatoes", "sugar_cane", "nether_wart",
                "melon", "pumpkin", "carved_pumpkin", "cactus", "cocoa", "red_mushroom", "brown_mushroom",
                "sunflower", "rose_bush"));
        assertEquals(flowers, SteadyCropPlan.rule("garden", true, false));
        assertEquals(crops, SteadyCropPlan.rule("garden", false, true));
        assertSame(Rule.NONE, SteadyCropPlan.rule("garden", false, false));
        for (String island : Set.of("hub", "farming_1", "")) {
            assertSame(Rule.NONE, SteadyCropPlan.rule(island, true, true));
        }
        var both = SteadyCropPlan.rule("garden", true, true);
        assertEquals(new Rule(flowers.centered(), crops.steady()), both);
        for (var id : both.steady()) assertTrue(CropBlocks.crop(id).isPresent(), id);
        for (var id : Set.of("minecraft:poppy", "minecraft:bamboo", "minecraft:short_grass")) {
            assertFalse(both.centered().contains(id));
            assertFalse(both.steady().contains(id));
        }
    }
}
