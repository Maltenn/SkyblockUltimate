package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HotspotSpotsTest {
    @Test
    void meanCapAndRecovery() {
        var spots = new HotspotSpots();
        Vec3 point = new Vec3(0, 64, 0);
        spots.learn(point);
        spots.learn(point.add(6, 0, 0));
        assertEquals(1, spots.size());
        assertEquals(point.add(3, 0, 0), spots.nearby(point));
        for (int i = 1; i <= 64; i++) spots.learn(point.add(i * 30, 0, 0));
        assertEquals(64, spots.size());
        assertNull(spots.nearby(point.add(30, 0, 0)));
        var encoded = spots.encode();
        assertEquals(encoded, HotspotSpots.decode(encoded.replace("v1;", "v1;0,0,0,0;bad;1,x,3,4;")).encode());
        assertEquals(0, HotspotSpots.decode("v2;1,2,3,4").size());
        assertNull(new HotspotSpots().nearby(point));
    }
}
