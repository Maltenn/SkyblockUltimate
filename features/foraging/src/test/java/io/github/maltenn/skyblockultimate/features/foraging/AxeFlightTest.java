package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AxeFlightTest {
    @Test void arcAndLimits() {
        Vec3 eye = new Vec3(.5, 10, .5);
        var path = AxeFlight.trace(eye, AxeFlight.direction(new Look(0, 0)), 50);
        assertEquals(1.7, path.points().get(4).z(), .001);
        assertEquals(9.992, path.points().get(8).y(), .001);
        assertTrue(path.points().get(12).y() < 9.984);
        assertTrue(path.points().getLast().distanceTo(eye) > 49.6);
        assertTrue(path.points().getLast().distanceTo(eye) <= 50);
        assertTrue(AxeFlight.trace(eye, AxeFlight.direction(new Look(0, -30)), 10).points().get(4).y() > 10);
        assertTrue(AxeFlight.trace(eye, new Vec3(0, -1, 0), 50).points().getLast().y() >= 2);
    }

    @Test void cornerBetweenTicks() {
        var path = AxeFlight.trace(new Vec3(.8, .5, .4), AxeFlight.direction(new Look(-45, 0)), 10);
        assertEquals(new Vec3(1, 0, 0), path.blocks().get(1));
        assertTrue(path.points().get(4).z() > 1);
        assertEquals(path.blocks().size(), new HashSet<>(path.blocks()).size());
    }
}
