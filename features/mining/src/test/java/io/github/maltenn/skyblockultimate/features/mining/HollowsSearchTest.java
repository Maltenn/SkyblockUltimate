package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.BitSet;
import java.util.Map;

class HollowsSearchTest {
    @Test void comparesExactCoverageAndSkipsKnownStructures() {
        var zones = HollowsGrid.zones(new ZoneMap());
        var bits = new BitSet();
        String missing = "Amber, Topaz";
        assertNull(HollowsSearch.next(null, Map.of(), zones, bits));
        assertNull(HollowsSearch.next("", Map.of(), zones, bits));
        assertEquals(Crystal.AMBER, HollowsSearch.next(missing, Map.of(), zones, bits).crystal());
        bits.set(512);
        assertEquals(Crystal.TOPAZ, HollowsSearch.next(missing, Map.of(), zones, bits).crystal());
        bits.set(0, 256);
        assertEquals(Crystal.AMBER, HollowsSearch.next(missing, Map.of(), zones, bits).crystal());
        var spots = Map.of(HollowsPlace.GOBLIN_QUEENS_DEN,
                new HollowsBook.Spot(new Vec3(300, 100, 600), HollowsBook.Evidence.NPC, ""));
        assertEquals(new HollowsSearch(Crystal.TOPAZ, 25), HollowsSearch.next(missing, spots, zones, bits));
        assertNull(HollowsSearch.next("Amber", spots, zones, bits));
    }
}
