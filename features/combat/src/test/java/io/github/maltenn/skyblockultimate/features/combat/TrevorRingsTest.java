package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

class TrevorRingsTest {
    private final TrevorRings rings = new TrevorRings();
    private final Vec3 origin = new Vec3(0, 60, 0);

    @Test
    void knownTargetAndAnchor() {
        Vec3 target = new Vec3(0, 100, -40);
        rings.read(origin, 40, 45);
        assertNull(rings.spot(target));
        rings.read(new Vec3(30, 129, 0), -29, 30);
        assertTrue(target.distanceTo(rings.spot(target)) < 2);
        assertTrue(rings.spot(new Vec3(0, 100, 40)).z() > 0);
        rings.level(target);
        assertNull(rings.latest());
        assertEquals(100., rings.height());
    }

    @Test
    void thirdRangeOverridesWrongAnchorAndExpires() {
        Vec3 wrong = new Vec3(0, 100, 40);
        rings.read(new Vec3(0, 80, -20), 20, 45);
        for (int i = 0; i < 3; i++) {
            rings.read(origin, 40, 45);
            rings.read(new Vec3(30, 129, 0), -29, 30);
            assertEquals(i == 2, rings.spot(wrong).z() > 0);
        }
    }

    @Test
    void limitsAndRounding() {
        assertFalse(rings.read(origin, 10, 0));
        assertFalse(rings.read(origin, 10, 91));
        assertFalse(rings.read(origin, 501, 45));
        assertTrue(rings.read(origin, 10, 90));
        assertEquals(0, rings.latest().radius());
        rings.read(origin, 10, 45);
        assertNull(rings.spot(null));
        rings.read(origin.add(21, 0, 0), 10, 45);
        assertEquals(10.5, rings.spot(null).x(), .001);
        rings.read(origin.add(23, 0, 0), 7, 45);
        assertEquals(30.5, rings.spot(null).x(), .001);
    }
}
