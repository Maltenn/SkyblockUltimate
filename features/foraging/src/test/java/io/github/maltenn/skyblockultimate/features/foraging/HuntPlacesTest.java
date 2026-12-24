package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class HuntPlacesTest {
    @Test void comeWithTheirLicence() {
        assertEquals(51, HuntPlaces.of("hideonleaf").size());
        assertEquals(28, HuntPlaces.of("hideonsun").size());
        assertEquals(8, HuntPlaces.of("honeyhive").size());
        assertEquals(20, HuntPlaces.of("hideyho").size());
        assertEquals(113, HuntPlaces.of("floor_drops").size());
        assertEquals(List.of(), HuntPlaces.of("birries"));
        assertNotNull(HuntPlaces.class.getResource("/data/foraging/hunt_places.LICENSE.txt"));
    }

    @Test void damagedRowsAreSkipped() {
        var places = HuntPlaces.parse("# x\nwhat,x,y,z,note\na,1,?,3,\na,1,2\na,1,2,3,node 4");
        assertEquals(List.of(new Vec3(1, 2, 3)), places.get("a"));
        assertEquals(1, places.size());
    }

    @Test void hivesAreFarEnoughApartForOneNestToMeanOnePlace() {
        var hives = HuntPlaces.of("honeyhive");
        for (var a : hives) for (var b : hives) {
            assertTrue(a.equals(b) || a.distanceTo(b) > 2 * HivePlaces.SAME);
        }
    }
}
