package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.StructureLocations.Source;
import org.junit.jupiter.api.Test;

class StructureLocationsTest {
    private final StructureLocations locations = new StructureLocations();
    private final Vec3 p = new Vec3(202, 31, 823);

    @Test
    void trustAndBounds() {
        for (Source source : Source.values()) {
            assertTrue(locations.learn("A", Crystal.JADE, p, source));
            if (source != Source.AREA_ENTRY) assertFalse(locations.learn("A", Crystal.JADE, p, Source.AREA_ENTRY));
        }
        assertFalse(locations.learn("A", Crystal.JADE, p, Source.CHAT_SHARE));
        assertEquals(Source.NPC, locations.spots("A").get(Crystal.JADE).source());
        assertFalse(locations.learn("B", Crystal.JADE, p.add(-1, 0, 0), Source.NPC));
        assertFalse(locations.learn("B", Crystal.JADE, p.add(0, -1, 0), Source.NPC));
        assertFalse(locations.learn("B", Crystal.JADE, p.add(0, 0, 1), Source.NPC));
    }

    @Test
    void isolatedAndBounded() {
        locations.learn("A", Crystal.AMBER, p, Source.COMPASS);
        assertTrue(locations.spots("B").isEmpty());
        for (int i = 1; i < 9; i++) {
            assertTrue(locations.spots("A").containsKey(Crystal.AMBER));
            locations.learn("B" + i, Crystal.TOPAZ, p, Source.NPC);
        }
        assertTrue(locations.spots("A").isEmpty());
        assertEquals(1, locations.spots("B1").size());
        locations.forget("B1");
        assertTrue(locations.spots("B1").isEmpty());
    }
}
