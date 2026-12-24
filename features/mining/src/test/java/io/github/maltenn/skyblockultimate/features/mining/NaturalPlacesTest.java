package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class NaturalPlacesTest {
    @Test
    void bundledList() {
        assertNotNull(NaturalPlaces.class.getResource("/data/mining/natural_veins.LICENSE.txt"));
        var all = NaturalPlaces.bundled();
        assertEquals(5345, all.size());
        assertSame(all, NaturalPlaces.bundled());
        Vec3 middle = new Vec3(660, 120, 670);
        int precursor = all.near(middle, 1000, Integer.MAX_VALUE, p -> {
            assertTrue(StructureLocations.inside(p), p.toString());
            assertNotSame(HollowsZone.NUCLEUS, new ZoneMap().topZone(p.x(), p.z()));
            return p.x() >= 513 && p.z() >= 513;
        }).size();
        assertTrue(precursor > 4900, "nearly all in the Precursor Remnants: " + precursor);
    }

    @Test
    void nearestFirstAcrossSquaresAndOneOfAVein() {
        Vec3 a = new Vec3(511, 100, 543), b = new Vec3(512, 100, 544), c = new Vec3(520, 100, 544), far = new Vec3(560, 100, 544);
        var places = new NaturalPlaces(List.of(far, c, b, a));
        Vec3 feet = new Vec3(511.5, 100, 543.5);
        assertEquals(List.of(a, c), places.near(feet, 24, 5, p -> true));
        assertEquals(List.of(b, c), places.near(feet, 24, 5, p -> !p.equals(a)));
        assertEquals(List.of(a), places.near(feet, 24, 1, p -> true));
        assertEquals(List.of(), places.near(new Vec3(-40, 100, -40), 24, 5, p -> true));
        assertEquals(List.of(), places.near(feet.add(0, 60, 0), 24, 5, p -> true));
    }
}
