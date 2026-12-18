package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProtectorSpotsTest {
    @Test
    void exactCoordinatesAndHeights() {
        assertEquals(6, ProtectorSpots.ALL.stream().map(ProtectorSpots.Spot::label).distinct().count());
        for (var s : ProtectorSpots.ALL) {
            for (int y = 5; y <= 9; y++) {
                var sighting = ProtectorSpots.head(new Vec3(s.x(), y, s.z())).orElseThrow();
                assertEquals(s, sighting.spot());
                assertEquals(y - 4, sighting.stage());
            }
            for (int y : List.of(4, 10)) assertTrue(ProtectorSpots.head(new Vec3(s.x(), y, s.z())).isEmpty());
            assertTrue(ProtectorSpots.head(new Vec3(s.x() + 1, 5, s.z())).isEmpty());
            assertEquals(s, ProtectorSpots.nearest(new Vec3(s.x(), 100, s.z() + 12)).orElseThrow());
            assertTrue(ProtectorSpots.nearest(new Vec3(s.x(), 0, s.z() + 12.1)).isEmpty());
            assertEquals(5, ProtectorSpots.distance(s, new Vec3(s.x() + 3, 90, s.z() + 4)));
        }
    }
}
