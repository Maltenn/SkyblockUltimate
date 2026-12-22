package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RescueRoutesTest {
    private List<Vec3> path(int length) {
        return List.of(new Vec3(0, 90, -2), new Vec3(5, 90, -2), new Vec3(10, 90, -2), new Vec3(length, 90, -2));
    }

    @Test void roundTripAndForget() {
        var routes = new RescueRoutes();
        for (String key : RescueRoutes.KEYS) assertTrue(routes.save(key, path(20), false, true));
        assertFalse(routes.save("mage_X", path(20), true, true));
        assertEquals(10, routes.encode().split("[|]").length);
        var copy = RescueRoutes.parse(routes.encode());
        assertEquals(routes.encode(), copy.encode());
        copy.forget("mage_S");
        assertEquals("none", copy.get("mage_S", false).source());
        assertEquals(path(20), copy.get("barbarian_S", false).stops());
        copy.forget("all");
        assertEquals("", copy.encode());
        for (var bad : List.of("x", "mage_S=0,1", "mage_S=0,1,abc", "mage_C=1,2,3|bad", "mage_Z=1,2,3"))
            assertEquals("", RescueRoutes.parse(bad).encode());
    }

    @Test void lengthAndManual() {
        var routes = new RescueRoutes();
        assertTrue(routes.save("mage_C", path(20), false, true));
        assertFalse(routes.save("mage_C", path(19), false, true));
        assertTrue(routes.save("mage_C", path(18), false, true));
        assertTrue(routes.save("mage_C", path(30), true, true));
        assertEquals(path(30), routes.get("mage_C", false).stops());
    }
}
