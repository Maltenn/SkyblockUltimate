package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import org.junit.jupiter.api.Test;

class WormholeSignalsTest {
    private boolean accepts(String type, int count, float speed) {
        var p = new Vec3(0, 0, 0);
        return WormholeSignals.accepts(new ParticleSent("minecraft:" + type, p, p, count, speed, false, 1));
    }

    @Test
    void signatures() {
        assertTrue(accepts("enchant", 4, -1.2f));
        assertTrue(accepts("portal", 5, .2509f));
        assertFalse(accepts("enchant", 3, -1.2f));
        assertFalse(accepts("portal", 6, .25f));
        assertFalse(accepts("portal", 5, .252f));
        assertFalse(accepts("enchant", 4, Float.NaN));
        assertFalse(accepts("witch", 5, .25f));
    }
}
