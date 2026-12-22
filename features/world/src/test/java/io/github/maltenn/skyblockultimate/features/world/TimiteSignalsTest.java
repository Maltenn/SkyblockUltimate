package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

class TimiteSignalsTest {
    @Test
    void exactAreas() {
        for (String area : List.of("Continuum", "The Mountaintop", "Trial Grounds", "Time-Torn Isles",
                "Wizardman Bureau", "Wizard Brawl", "Walk of Fame", "Time Chamber")) assertTrue(inMountaintop(area));
        for (String area : List.of("Mountaintop", "the mountaintop", "Continuum ", "Dreadfarm", ""))
            assertFalse(inMountaintop(area));
    }

    @Test
    void panesItemsAndMaximumReach() {
        assertNull(ore("minecraft:blue_stained_glass"));
        assertNull(ore("minecraft:cyan_stained_glass_pane"));
        assertEquals(Ore.YOUNGITE, ore("minecraft:light_blue_stained_glass_pane"));
        assertEquals(Ore.TIMITE, ore("minecraft:blue_stained_glass_pane"));
        assertEquals(Ore.OBSOLITE, ore("minecraft:purple_stained_glass_pane"));
        assertEquals(ore(YOUNG_BLOCK), PICKAXES.get("ANTI_SENTIENT_PICKAXE"));
        assertEquals(ore(TIMITE_BLOCK), PICKAXES.get("EON_PICKAXE"));
        assertEquals(ore(OBSOLITE_BLOCK), PICKAXES.get("CHRONO_PICKAXE"));
        for (Ore ore : Ore.values()) assertEquals(ore, ORES.get(ore.name()));
    }

    static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), "", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }
}
