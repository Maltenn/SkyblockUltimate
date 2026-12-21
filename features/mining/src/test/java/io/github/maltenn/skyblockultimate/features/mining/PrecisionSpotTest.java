package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.mining.PrecisionSpot.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class PrecisionSpotTest {
    private final PrecisionSpot spot = new PrecisionSpot();
    private final Vec3 block = new Vec3(-10, 64, 0);
    private final Vec3 top = block.add(.5, 1.1, .5);

    @Test void filtersAndHoldsNewest() {
        assertTrue(spot.offer(CRIT, top, block, 0));
        assertFalse(spot.offer(HAPPY, block.add(.5, 1.3, .5), block, 50));
        assertFalse(spot.offer("minecraft:flame", top, block, 100));
        assertEquals(State.OFF, spot.state());
        assertTrue(spot.live(399));
        assertFalse(spot.live(400));
        spot.hold(100);
        assertTrue(spot.offer(HAPPY, top, block, 500));
        assertFalse(spot.offer(CRIT, top.add(.2, 0, 0), block, 499));
        assertEquals(top, spot.position());
        assertTrue(spot.live(599));
        assertFalse(spot.live(600));
    }

    @Test void graceOnlyAtSameSpot() {
        spot.offer(HAPPY, top, block, 0);
        spot.offer(CRIT, top, block, 100);
        assertEquals(State.AIMED, spot.state());
        spot.offer(CRIT, top, block, 300);
        assertEquals(State.OFF, spot.state());
        spot.offer(HAPPY, top, block, 320);
        spot.offer(CRIT, top.add(.2, 0, 0), block, 330);
        assertEquals(State.OFF, spot.state());
        spot.target(block.add(0, 1, 0));
        assertFalse(spot.live(331));
    }

    @Test void sides() {
        face("up", .5, 1.1, .5);
        face("down", .5, -.1, .5);
        face("north", .5, .5, -.1);
        face("south", .5, .5, 1.1);
        face("east", 1.1, .5, .5);
        face("west", -.1, .5, .5);
    }

    private void face(String side, double x, double y, double z) {
        assertTrue(spot.offer(CRIT, block.add(x, y, z), block, 0));
        assertEquals(side, spot.face());
        assertEquals(.09, spot.surface().center().distanceTo(spot.position()), .00001);
    }
}
