package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsZone.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ZonePatternsTest {
    @Test void onlyWholeZoneNames() {
        assertEquals(1, ZonePatterns.ALL.size());
        assertEquals(6, ZonePatterns.ZONE.examples().size());
        for (var zone : values()) assertSame(zone, HollowsZone.of(zone.label));
        for (String room : new String[]{"Jungle Temple", "Fairy Grotto", "Khazad-dûm", "Dwarven Mines"}) {
            assertNull(HollowsZone.of(room));
        }
    }
}
