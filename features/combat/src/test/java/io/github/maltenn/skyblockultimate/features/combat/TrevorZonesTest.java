package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;

class TrevorZonesTest {
    /** The shipped file: every zone Trevor names, inside the box of the Mushroom Desert. */
    @Test
    void bundledZones() {
        var zones = new TrevorZones("");
        for (String name : TrevorZones.NAMES) {
            Vec3 p = zones.anchor(name, true);
            assertNotNull(p, name);
            assertTrue(p.x() > 90 && p.x() < 390 && p.z() > -610 && p.z() < -350, name + p);
            assertNull(zones.anchor(name, false));
        }
        assertEquals(new Vec3(251.5, 143, -481.5), zones.anchor("Desert Mountain", true));
        zones.sample("Oasis", new Vec3(130, 70, -450));
        assertEquals(new Vec3(130, 70, -450), zones.anchor("Oasis", true));
        assertEquals("Oasis=130,70,-450,1", zones.save(), "Bundled places are not saved as learned");
    }

    @Test
    void meanCapAndRoundTrip() {
        var zones = new TrevorZones("");
        assertNull(zones.anchor("Oasis", false));
        for (int i = 0; i < 200; i++) assertTrue(zones.sample("Oasis", new Vec3(i * 2, 50, -10)));
        assertFalse(zones.sample("Oasis", new Vec3(0, 0, 0)));
        assertFalse(zones.sample("Elsewhere", new Vec3(0, 0, 0)));
        assertEquals("Oasis=199,50,-10,200", zones.save());
        assertEquals(zones.save(), new TrevorZones(zones.save()).save());
        assertEquals("", new TrevorZones(zones.save() + ";bad").save());
        assertEquals("", new TrevorZones("Oasis=0,2,no,4").save());
        assertEquals("", new TrevorZones("Oasis=0,2,3,201").save());
    }

    @Test
    void fallbackAndForget() {
        var fallback = new Vec3(0, 1, 2);
        var zones = new TrevorZones("Oasis=4,5,6,1", Map.of("Oasis", fallback));
        assertEquals(new Vec3(4, 5, 6), zones.anchor("Oasis", true));
        zones.forget();
        assertEquals(fallback, zones.anchor("Oasis", true));
        assertNull(zones.anchor("Oasis", false));
        assertEquals("", zones.save());
    }
}
