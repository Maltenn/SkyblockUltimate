package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class FloorDropSpotsTest {
    private final FloorDropSpots spots = new FloorDropSpots(1);
    private static final Vec3 POINT = new Vec3(10.3, 65.2, -4.7);

    @Test void threeStringsConfirmMoveAndTake() {
        var spots = new FloorDropSpots(1);
        var feet = new Vec3(0, 64, 0);
        spots.offer(new Vec3(5.5, 65.2, .5), 0);
        assertTrue(spots.live(0, 1000, true).isEmpty());
        assertEquals(1, spots.live(0, 1000, false).size());
        var two = List.of(new Vec3(6.2, 64.1, .2), new Vec3(6.5, 64.1, .5));
        assertFalse(spots.displays(two, feet, 44, 100));
        var three = List.of(two.get(0), two.get(1), new Vec3(6.8, 64.9, .8));
        assertTrue(spots.displays(three, feet, 44, 200));
        assertFalse(spots.displays(three, feet, 44, 900));
        assertEquals(6, spots.live(1800, 1000, true).getFirst().x());
        // Too far off to say, then close enough to know it is gone.
        assertFalse(spots.displays(List.of(), new Vec3(60, 64, 0), 44, 1800));
        assertTrue(spots.displays(List.of(), feet, 44, 1800));
        assertTrue(spots.empty());
        spots.offer(new Vec3(5.5, 65.2, .5), 2000);
        assertFalse(spots.displays(List.of(new Vec3(9, 64, 0), new Vec3(9, 64, 0), new Vec3(9, 64, 0)), feet, 44, 2000));
        assertTrue(spots.live(2000, 1000, true).isEmpty());
    }

    @Test void offsetAndSpreadStayAnchoredToFirstBlock() {
        var first = spots.offer(POINT, 0).orElseThrow();
        assertEquals(new FloorDropSpots.Spot(10, 64, -5, 1, 0, 0, true), first);
        assertEquals(new Vec3(10.5, 64.5, -4.5), first.centre());
        assertTrue(spots.offer(POINT.add(1, 1, 1), 1).isEmpty());
        assertTrue(spots.offer(POINT.add(2, 0, 0), 2).isPresent());
        assertTrue(spots.offer(POINT.add(0, 2, 0), 3).isPresent());
        assertEquals(3, spots.live(3, 5000).size());
        assertEquals(2, spots.live(3, 5000).getFirst().particles());
    }

    @Test void restartAfterFiveSecondsAndConfirmOnlyOnce() {
        var pending = new FloorDropSpots(3);
        assertTrue(pending.offer(POINT, 0).isEmpty());
        assertTrue(pending.offer(POINT, 4000).isEmpty());
        assertTrue(pending.offer(POINT, 5001).isEmpty());
        assertTrue(pending.offer(POINT, 6000).isEmpty());
        assertTrue(pending.live(6000, 20000).isEmpty());
        var confirmed = pending.offer(POINT, 10001).orElseThrow();
        assertEquals(5001, confirmed.first());
        assertEquals(3, confirmed.particles());
        assertTrue(pending.offer(POINT, 16000).isEmpty());
        assertEquals(1, pending.live(16000, 20000).size());
    }

    @Test void lingerFromLastSparkle() {
        spots.offer(POINT, 0);
        assertTrue(spots.offer(POINT, 100).isEmpty());
        assertEquals(1, spots.live(5099, 5000).size());
        assertTrue(spots.live(5100, 5000).isEmpty());
        assertTrue(spots.empty());
        spots.offer(POINT, 6000);
        assertTrue(spots.offer(POINT, 11000, 5000).isPresent());
    }

    @Test void blockAndOneAboveOnly() {
        spots.offer(POINT, 0);
        assertFalse(spots.removeAt(10, 66, -5));
        assertTrue(spots.removeAt(10, 65, -5));
        spots.offer(POINT, 1);
        assertTrue(spots.removeAt(10, 64, -5));
        assertTrue(spots.empty());
    }

    @Test void nearestWithinFourInclusive() {
        var far = spots.offer(POINT, 0).orElseThrow();
        var close = spots.offer(POINT.add(3, 0, 0), 1).orElseThrow();
        var feet = far.centre().add(4, 0, 0);
        assertEquals(close, spots.removeNearest(feet, 4).orElseThrow());
        assertTrue(spots.removeNearest(feet.add(.01, 0, 0), 4).isEmpty());
        assertEquals(far, spots.removeNearest(feet, 4).orElseThrow());
    }

    @Test void oldestEvictedAndClearResetsBudget() {
        for (int i = 0; i < 17; i++) spots.offer(POINT.add(2 * i, 0, 0), i);
        assertEquals(16, spots.live(17, 5000).size());
        assertFalse(spots.removeAt(10, 64, -5));
        assertTrue(spots.removeAt(12, 64, -5));
        spots.clear();
        assertTrue(spots.empty());
        for (int i = 0; i < 200; i++) spots.offer(POINT, 900);
        assertEquals(200, spots.live(900, 5000).getFirst().particles());
        assertTrue(spots.offer(POINT.add(3, 0, 0), 999).isEmpty());
        assertTrue(spots.offer(POINT.add(3, 0, 0), 1000).isPresent());
    }
}
