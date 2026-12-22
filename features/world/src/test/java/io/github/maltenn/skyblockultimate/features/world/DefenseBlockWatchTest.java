package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class DefenseBlockWatchTest {
    private static final String AIR = "minecraft:air", STONE = "minecraft:stone";
    private static final String GLASS = "minecraft:light_blue_stained_glass", DIAMOND = "minecraft:diamond_block";
    private static final Vec3 FEET = new Vec3(.5, .5, .5);
    private final DefenseBlockWatch watch = new DefenseBlockWatch();

    private boolean change(int x, String from, String to) {
        return watch.change(new BlockChanged(from, to, new Vec3(x, 0, 0), 10), FEET, 16);
    }

    @Test
    void requiresAirAndRangeAndClearsOnReplacementOrTimeout() {
        assertEquals(17, DefenseBlockWatch.IDS.size());
        assertFalse(change(2, AIR, STONE));
        assertFalse(change(3, STONE, GLASS));
        assertFalse(change(17, AIR, GLASS));
        assertTrue(change(16, AIR, GLASS));
        assertTrue(change(5, AIR, DIAMOND));
        assertEquals(5, watch.marks(20, FEET, 16, 1, List.of()).getFirst().distance());
        change(5, DIAMOND, STONE);
        var remaining = watch.marks(60009, FEET, 16, 8, List.of());
        assertEquals(1, remaining.size());
        assertEquals(16, remaining.getFirst().distance());
        assertTrue(watch.marks(60010, FEET, 16, 8, List.of()).isEmpty());
    }

    private BodySeen body(int id, double x, String variant, double health) {
        var feet = FEET.add(x, -1, 0);
        return new BodySeen(id, "minecraft:player", variant, feet, Box.around(feet, 1, 2),
                OptionalDouble.of(health), OptionalDouble.of(20));
    }

    private DefenseBlockWatch.Owner owner(BodySeen... bodies) {
        return watch.marks(20, FEET, 16, 8, List.of(bodies)).getFirst().owner();
    }

    @Test
    void requiresKnownInjuriesAndFollowsNearestNpcCenter() {
        change(0, AIR, GLASS);
        assertNull(owner(body(1, 1, "real", 5), body(2, 2, "npc", 20), body(3, 15.1, "npc", 4),
                new BodySeen(4, "minecraft:player", "npc", FEET, Box.around(FEET, 1, 2))));
        var edge = body(5, 15, "npc", 10);
        assertEquals(5, owner(edge).id());
        assertEquals(6, owner(edge, body(6, 4, "npc", 5)).id());
        assertEquals(FEET.add(3, 0, 0), owner(body(6, 3, "npc", 5)).center());
        change(0, GLASS, AIR);
        assertTrue(watch.empty());
    }
}
