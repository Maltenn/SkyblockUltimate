package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import org.junit.jupiter.api.Test;

class LivingMetalWatchTest {
    private static final Vec3 FEET = new Vec3(.5, .5, .5);
    private final LivingMetalWatch watch = new LivingMetalWatch();

    private LivingMetalWatch.Move side(int x, boolean loss, long time) {
        String lapis = LivingMetalWatch.LAPIS;
        String stone = "minecraft:stone";
        return watch.change(new BlockChanged(loss ? lapis : stone, loss ? stone : lapis,
                new Vec3(x, 0, 0), time), FEET, 16);
    }

    @Test
    void pairsAtLimitsAndEndsWhenDestinationChanges() {
        assertNull(side(14, true, 0));
        var move = side(16, false, 1500);
        assertEquals(new Vec3(14, 0, 0), move.from());
        assertEquals(100, watch.active(1600, 4, FEET, 16).getFirst().age(1600));
        side(16, true, 1700);
        assertTrue(watch.active(1700, 4, FEET, 16).isEmpty());
    }

    @Test
    void reverseOrderChoosesNearestOnceAndExpires() {
        side(2, false, 0);
        side(1, false, 1);
        assertEquals(new Vec3(1, 0, 0), side(0, true, 2).to());
        assertNull(side(-1, true, 3));
        assertEquals(1, watch.active(4001, 4, FEET, 16).size());
        assertTrue(watch.active(4002, 4, FEET, 16).isEmpty());
    }

    @Test
    void rejectsLateDistantSamePositionAndBeyondRange() {
        side(0, true, 0);
        assertNull(side(1, false, 1501));
        assertNull(side(4, true, 1502));
        assertNull(side(4, false, 1503));
        side(16, true, 1504);
        assertNull(side(17, false, 1505));
    }

    @Test
    void keepsSixNewest() {
        for (int i = 0; i < 7; i++) {
            side(i * 2, true, i);
            assertNotNull(side(i * 2 + 1, false, i));
        }
        var moves = watch.active(10, 4, FEET, 16);
        assertEquals(6, moves.size());
        assertEquals(1, moves.getFirst().started());
        assertEquals(6, moves.getLast().started());
    }
}
