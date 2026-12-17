package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.List;
import org.junit.jupiter.api.Test;

class BurrowOrderTest {
    private final Vec3 player = new Vec3(0, 0, 0);

    private Burrow at(int x) {
        return new Burrow("b" + x, x, 0, 0, BurrowKind.UNKNOWN, new Vec3(x, 0, 0), 0, 0);
    }

    @Test
    void chainsFromLastPickAndCaps() {
        var all = List.of(at(-4), at(6), at(3));
        assertEquals(List.of(at(3), at(6), at(-4)), BurrowOrder.order(all, player, null, 10));
        assertEquals(List.of(at(3), at(6)), BurrowOrder.order(all, player, null, 2));
        assertTrue(BurrowOrder.order(List.of(), player, null, 10).isEmpty());
    }

    @Test
    void switchRequiresBothMargins() {
        assertEquals(at(5), first(3, 5));
        assertEquals(at(30), first(27, 30));
        assertEquals(at(17), first(17, 20));
    }

    private Burrow first(int near, int old) {
        return BurrowOrder.order(List.of(at(near), at(old)), player, at(old).id(), 1).getFirst();
    }
}
