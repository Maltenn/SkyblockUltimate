package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.world.FloatingArrow;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class WormholeArrowsTest {
    private static final Vec3 SELF = new Vec3(0, 70, 0), EAST = new Vec3(100, 60, 5), SOUTH = new Vec3(0, 60, 40),
            FAR_EAST = new Vec3(300, 60, 60);
    private static final List<Vec3> PLACES = List.of(EAST, SOUTH, FAR_EAST);
    private final WormholeArrows arrows = new WormholeArrows();

    private static FloatingArrow arrow(double x, double z) {
        return new FloatingArrow(1, SELF, new Vec3(x, 0, z));
    }

    @Test
    void theBestAimedPlaceWinsAndTheNearestArrowLeads() {
        assertEquals(EAST, arrows.update(List.of(arrow(1, 0)), SELF, PLACES, 0));
        assertEquals(SOUTH, arrows.update(List.of(arrow(1, 0), arrow(0, 1)), SELF, PLACES, 100));
        assertNull(new WormholeArrows().update(List.of(arrow(-1, 0)), SELF, PLACES, 200));
    }

    @Test
    void aFlickerKeepsTheWayAndArrivingEndsIt() {
        arrows.update(List.of(arrow(0, 1)), SELF, PLACES, 0);
        assertEquals(SOUTH, arrows.update(List.of(), SELF, PLACES, 5_000));
        assertNull(arrows.update(List.of(), SELF, PLACES, 5_001));
        arrows.update(List.of(arrow(0, 1)), SELF, PLACES, 6_000);
        assertNull(arrows.update(List.of(arrow(0, 1)), new Vec3(0, 60, 33), PLACES, 6_100));
    }
}
