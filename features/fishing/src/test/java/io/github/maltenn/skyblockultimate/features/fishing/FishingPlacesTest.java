package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FishingPlacesTest {
    @Test
    void comeWithTheirLicence() {
        Map.of("hub", 8, "spiders_den", 6, "backwater_bayou", 13, "crimson_isle", 42, "the_park", 4, "jerrys_workshop", 3,
                "lotus_atoll", 21, "torrhus_canyon", 10).forEach((island, count) ->
                assertEquals(count, FishingPlaces.of(FishingPlaces.HOTSPOT, island).size(), island));
        assertEquals(16, FishingPlaces.of(FishingPlaces.WORMHOLE, "crimson_isle").size());
        assertEquals(23, FishingPlaces.of(FishingPlaces.WORMHOLE, "lotus_atoll").size());
        assertEquals(List.of(), FishingPlaces.of(FishingPlaces.WORMHOLE, "hub"));
        assertEquals(List.of(), FishingPlaces.of(FishingPlaces.HOTSPOT, "dwarven_mines"));
        assertNotNull(FishingPlaces.class.getResource("/data/fishing/fishing_places.LICENSE.txt"));
    }

    @Test
    void damagedRowsAreSkipped() {
        var places = FishingPlaces.parse("# x\nkind,island,x,y,z,note\na,b,1,?,3,\na,b,1,2,3\na,b,-1,2,3,node 4");
        assertEquals(Map.of("a b", List.of(new Vec3(-.5, 2, 3.5))), places);
    }

    /** The tags of the four hotspots in our live Hub recordings of 2026-12-17. */
    @Test
    void everyRecordedHotspotMeansOnePlace() {
        var places = FishingPlaces.of(FishingPlaces.HOTSPOT, "hub");
        for (var tag : List.of(new Vec3(40.5, 68.492, -52.5), new Vec3(50.5, 68.492, -17.5),
                new Vec3(81, 63.492, -31), new Vec3(88, 63.492, -59))) {
            assertEquals(1, places.stream().filter(p -> p.distanceTo(tag) <= FishingPlaces.SAME).count(), "" + tag);
            assertEquals(7, FishingPlaces.unseen(FishingPlaces.HOTSPOT, "hub", List.of(tag)).size());
        }
        assertEquals(places, FishingPlaces.unseen(FishingPlaces.HOTSPOT, "hub", List.of(new Vec3(0, 70, 0))));
    }

    @Test
    void aSightingLeavesItsNeighbourAlone() {
        // Two places in Torrhus Canyon, 4 blocks apart.
        var left = FishingPlaces.unseen(FishingPlaces.HOTSPOT, "torrhus_canyon", List.of(new Vec3(-650, 104, 170)));
        assertFalse(left.contains(new Vec3(-650.5, 103, 169.5)));
        assertTrue(left.contains(new Vec3(-651.5, 103, 165.5)));
    }
}
