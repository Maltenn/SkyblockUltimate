package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class KillZoneTest {
    private final KillZone zone = new KillZone();

    @Test
    void rhythmAndSound() {
        zone.line(1, 0);
        assertNull(zone.arena);
        assertTrue(zone.sound);
        assertEquals(2750, zone.left(0));
        zone.line(2, 100);
        assertEquals(1500, zone.left(100));
        zone.line(3, 1100);
        assertEquals(4500, zone.left(1100));
        zone.line(4, 1400);
        assertEquals(2400, zone.left(1400));
        zone.line(8, 1600);
        assertEquals(1000, zone.left(1600));
        assertFalse(zone.sound);
        zone.line(9, 1850);
        assertTrue(zone.sound);
        zone.line(12, 2100);
        assertEquals(0, zone.left(2100));
        assertFalse(zone.sound);
        zone.expire(3599);
        assertTrue(zone.active);
        zone.expire(3600);
        assertFalse(zone.active);
        zone.line(1, 3601);
        assertTrue(zone.sound);
        assertEquals(2750, zone.left(3601));
    }

    @Test
    void freezesTheLastSafeSample() {
        var p = new Vec3(1, 2, 3);
        zone.sample(0, p);
        zone.sample(1, p.add(1, 0, 0));
        zone.line(1, 1000);
        zone.line(2, 1250);
        assertEquals(p, zone.arena);
        zone.expire(2750);
        assertNull(zone.arena);
        zone.line(1, 3000);
        assertNull(zone.arena);
    }
}
