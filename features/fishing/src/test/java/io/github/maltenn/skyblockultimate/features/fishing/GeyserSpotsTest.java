package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeyserSpotsTest {
    private static final Vec3 BASE = new Vec3(0, 117.95, 0);
    private static final Vec3 SPREAD = new Vec3(.1f, .6f, .1f);
    private final GeyserSpots spots = new GeyserSpots();

    static ParticleSent cloud(Vec3 at, long now) {
        return new ParticleSent("minecraft:cloud", at, SPREAD, 15, .05f, false, now);
    }

    @Test
    void signature() {
        assertTrue(TrophySpotSignals.geyser(cloud(BASE, 0)));
        assertTrue(TrophySpotSignals.geyser(new ParticleSent("minecraft:cloud", BASE, SPREAD, 15, false, 0)));
        for (var delta : List.of(new Vec3(.002, 0, 0), new Vec3(0, -.002, 0), new Vec3(0, 0, .002)))
            assertFalse(TrophySpotSignals.geyser(new ParticleSent("minecraft:cloud", BASE,
                    SPREAD.add(delta.x(), delta.y(), delta.z()), 15, .05f, true, 0)));
        assertFalse(TrophySpotSignals.geyser(new ParticleSent("minecraft:cloud", BASE, SPREAD, 14, .05f, false, 0)));
        assertFalse(TrophySpotSignals.geyser(new ParticleSent("minecraft:cloud", BASE, SPREAD, 15, .06f, false, 0)));
        assertFalse(TrophySpotSignals.geyser(new ParticleSent("minecraft:geyser", BASE, SPREAD, 15, .05f, false, 0)));
    }

    @Test
    void confirmationPreservesCenterAndExpiresSinceLastPacket() {
        spots.accept(cloud(BASE, 0));
        assertTrue(spots.visible(BASE, 0).isEmpty());
        spots.accept(cloud(BASE.add(1.5, 9, 0), 500));
        assertEquals(List.of(BASE), spots.visible(BASE, 10499));
        spots.accept(cloud(BASE, 10500));
        assertTrue(spots.visible(BASE, 10500).isEmpty());
    }

    @Test
    void fourOnlyAndDistanceLimit() {
        for (int i = 0; i < 10; i++) spots.accept(cloud(BASE.add(i / 2 * 3, 0, 0), i));
        assertEquals(4, spots.visible(BASE, 10).size());
        assertEquals(List.of(BASE), spots.visible(BASE.add(-64, 0, 0), 10));
        assertTrue(spots.visible(BASE, 10009).isEmpty());
    }

    @Test
    void lavaAndCircularRange() {
        assertTrue(GeyserSpots.inside(BASE, new Vec3(2, 121, 0), true));
        assertFalse(GeyserSpots.inside(BASE, BASE.add(0, 0, 2.1), true));
        assertFalse(GeyserSpots.inside(BASE, BASE.add(2, 0, 2), true));
        assertFalse(GeyserSpots.inside(BASE, BASE.add(0, 4, 0), true));
        assertFalse(GeyserSpots.inside(BASE, BASE, false));
        assertFalse(GeyserSpots.inside(BASE, null, true));
    }
}
