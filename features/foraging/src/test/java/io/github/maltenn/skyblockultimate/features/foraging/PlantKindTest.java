package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.foraging.PlantKind.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PlantKindTest {
    @Test
    void onlyExactIdsOnTheRightIslands() {
        assertEquals(LUSHLILAC, of("minecraft:flowering_azalea"));
        assertEquals(SEA_LUMIES, of("minecraft:sea_pickle"));
        assertEquals(RUBY_VEILSHROOM, of("minecraft:crimson_fungus"));
        for (var other : List.of("azalea", "flowering_azalea_leaves", "potted_flowering_azalea_bush", "warped_fungus")) {
            assertNull(of("minecraft:" + other));
        }
        for (var id : List.of("galatea", "foraging_2")) assertEquals(Set.of(LUSHLILAC, SEA_LUMIES), forIsland(id));
        for (var id : List.of("torrhus_canyon", "foraging_3")) assertEquals(Set.of(RUBY_VEILSHROOM), forIsland(id));
        assertTrue(forIsland("hub").isEmpty());
    }
}
