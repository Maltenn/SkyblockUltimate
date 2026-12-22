package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;

class TrevorZonesTest {
    @Test
    void meanCapAndRoundTrip() {
        var zones = new TrevorZones("");
        assertNull(zones.anchor("Oasis", true));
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
