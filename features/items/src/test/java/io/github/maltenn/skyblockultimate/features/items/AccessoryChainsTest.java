package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AccessoryChainsTest {
    @Test void snapshot() {
        var data = AccessoryChains.bundled();
        assertEquals(180, data.size());
        assertEquals(Set.of("SCAVENGER_RING"), data.next("SCAVENGER_TALISMAN"));
        assertEquals(Set.of("SCAVENGER_ARTIFACT"), data.next("SCAVENGER_RING"));
        assertEquals(Set.of("WITHER_RELIC"), data.next("WITHER_ARTIFACT"));
        assertEquals(Set.of("HUNTER_TALISMAN", "HUNTER_RING", "ETHOLOGIST_ARTIFACT"), data.family("HUNTER_RING"));
        assertEquals("npc_shop", data.step("BAT_TALISMAN", "BAT_RING").kind());
    }
}
