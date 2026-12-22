package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CleanTreesPlanTest {
    @Test
    void onlyCustomTreeIslands() {
        var blocks = Set.of("stripped_spruce_log", "stripped_spruce_wood", "mangrove_log", "mangrove_wood",
                "stripped_birch_log", "stripped_birch_wood", "stripped_mangrove_log", "stripped_mangrove_wood",
                "mangrove_leaves", "azalea_leaves", "oak_leaves");
        for (String island : List.of("foraging_2", "foraging_3", "galatea", "torrhus_canyon")) {
            var plan = CleanTreesPlan.plan(island, true, false, false, false);
            assertTrue(plan.active());
            assertEquals(new TreeDebris(true, false, blocks, false, false, AxeTrees.AXES), plan);
            assertEquals(new TreeDebris(false, true, blocks, false, false, AxeTrees.AXES), CleanTreesPlan.plan(island, false, true, false, false));
            assertFalse(CleanTreesPlan.plan(island, false, false, false, false).active());
            assertEquals(new TreeDebris(false, false, blocks, true, false, AxeTrees.AXES),
                    CleanTreesPlan.plan(island, false, false, true, false));
            assertEquals(new TreeDebris(false, false, blocks, false, true, AxeTrees.AXES),
                    CleanTreesPlan.plan(island, false, false, false, true));
        }
        for (String island : List.of("foraging_1", "the_park")) {
            var park = new TreeDebris(false, false, Set.of(), false, true, AxeTrees.AXES);
            assertEquals(park, CleanTreesPlan.plan(island, true, true, true, true));
            assertEquals(park, CleanTreesPlan.plan(island, false, false, false, true));
            assertEquals(TreeDebris.NONE, CleanTreesPlan.plan(island, true, true, true, false));
        }
        for (String island : List.of("hub", "")) {
            assertEquals(TreeDebris.NONE, CleanTreesPlan.plan(island, true, true, true, true));
            assertEquals(TreeDebris.NONE, CleanTreesPlan.plan(island, true, true, false, false));
        }
    }
}
