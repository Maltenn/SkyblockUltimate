package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DangerReachTest {
    private final Vec3 feet = new Vec3(0, 64, 0);

    @Test
    void horizontalGapIncludesEdge() {
        Box body = Box.around(feet, 10, 10);
        assertEquals(0, DangerReach.gap(body, feet));
        assertEquals(0, DangerReach.gap(body, feet.add(-5, 30, 5)));
        assertEquals(5, DangerReach.gap(body, feet.add(8, -5, -9)));
    }

    private Mob mob(String name, int x, int height) {
        return new Mob(1, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(), feet.add(x, height, 0), Optional.empty());
    }

    @Test
    void nearestAboveByHorizontalDistance() {
        var mobs = List.of(mob("Dropship", 0, 0), mob("Dropship", 1, 2), mob("Dropship Pilot", 1, 8),
                mob("Dropship", 6, 4), mob("Kuudra Dropship", -4, 20));
        assertTrue(DangerReach.dropship(mobs, feet, 3).isEmpty());
        var ship = DangerReach.dropship(mobs, feet, 6).orElseThrow();
        assertEquals("Kuudra Dropship", ship.name());
        assertEquals(4, ship.distance());
    }
}
