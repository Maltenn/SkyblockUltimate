package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.features.world.RouteWalker.Outcome;
import io.github.maltenn.skyblockultimate.features.world.RouteWalker.Rules;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RouteWalkerTest {
    static final RouteBook.Route ROUTE = RouteBook.from(IntStream.rangeClosed(1, 5)
            .mapToObj(i -> new Waypoint("gem " + i * 10, i * 10, 70, 0, -1)).toList()).getFirst();
    static final Rules LOOP = new Rules(3, false, 2, true, true, false);
    private final RouteWalker walk = new RouteWalker(ROUTE, LOOP);

    static Vec3 at(int i) {
        return new Vec3(i * 10 + 0.5, 70, 0.5);
    }

    @Test
    void startsAndHeight() {
        walk.start(at(3), true);
        assertEquals(2, walk.target());
        walk.start(at(3), false);
        assertEquals(0, walk.target());
        assertEquals(Outcome.NONE, walk.sample(at(1).add(0, 4, 0), 0));
        walk.configure(new Rules(3, true, 2, true, true, false));
        assertEquals(Outcome.REACHED, walk.sample(at(1).add(3, 40, 0), 1));
        assertEquals(1, walk.target());
    }

    @Test
    void boundedCatchUp() {
        assertEquals(Outcome.NONE, walk.sample(at(4), 1));
        assertEquals(Outcome.CAUGHT_UP, walk.sample(at(3), 2));
        assertEquals(2, walk.skipped());
        assertEquals(3, walk.target());
    }

    @Test
    void backwardsRequiresConsecutiveScans() {
        walk.configure(new Rules(3, false, 0, true, true, false));
        walk.start(at(4), true);
        walk.sample(at(4), 0);
        assertEquals(Outcome.NONE, walk.resync(at(2), 1));
        assertEquals(Outcome.NONE, walk.resync(at(3), 2));
        assertEquals(Outcome.NONE, walk.resync(at(2), 3));
        assertEquals(Outcome.RESYNCED, walk.resync(at(2), 4));
        assertEquals(2, walk.target());
    }

    @Test
    void lapClockAndBest() {
        for (int i = 1; i <= 5; i++) walk.sample(at(i), i * 1000L);
        assertEquals(0, walk.lap());
        assertEquals(Outcome.LAP, walk.sample(at(1), 6000));
        assertEquals(5000, walk.lapMillis());
        for (int i = 2; i <= 5; i++) walk.sample(at(i), 6000 + i * 1000L);
        walk.sample(at(1), 12000);
        assertEquals(2, walk.lap());
        assertEquals(6000, walk.lapMillis());
        assertEquals(5000, walk.bestLapMillis());
    }

    /** The last or the first stop may be the skipped one: the round is walked all the same. */
    @Test
    void aStopSkippedAtTheWrapStillEndsTheLap() {
        for (int i = 1; i <= 4; i++) walk.sample(at(i), i * 1000L);
        assertEquals(Outcome.LAP, walk.sample(at(1), 6000));
        assertEquals(5000, walk.lapMillis());
        assertEquals(1, walk.skipped());
        for (int i = 2; i <= 5; i++) walk.sample(at(i), 5000 + i * 1000L);
        assertEquals(Outcome.LAP, walk.sample(at(2), 13000));
        assertEquals(7000, walk.lapMillis());
        assertEquals(2, walk.lap());
    }

    @Test
    void turningBackToTheStartIsNoLap() {
        for (int i = 1; i <= 3; i++) walk.sample(at(i), i * 1000L);
        assertEquals(Outcome.CAUGHT_UP, walk.sample(at(1), 4000));
        assertEquals(0, walk.lap());
    }

    @Test
    void finishWaitsForJump() {
        walk.configure(new Rules(3, false, 2, true, false, false));
        walk.start(at(5), true);
        assertEquals(Outcome.FINISHED, walk.sample(at(5), 0));
        assertTrue(walk.finished());
        assertEquals(-1, walk.target());
        assertEquals(Outcome.NONE, walk.sample(at(1), 1));
        assertTrue(walk.jump(20));
        assertFalse(walk.finished());
        assertEquals(1, walk.target());
        assertTrue(walk.jump(21));
        assertEquals(2, walk.target());
        assertFalse(walk.jump(51));
    }

    @Test
    void aSecondRunWithoutLoopHasItsOwnClock() {
        walk.configure(new Rules(3, false, 0, true, false, false));
        for (int i = 1; i <= 5; i++) walk.sample(at(i), i * 1000L);
        assertTrue(walk.finished());
        assertEquals(4000, walk.elapsed(5000));
        walk.resync(at(1), 60_000);
        assertEquals(Outcome.RESYNCED, walk.resync(at(1), 60_500));
        for (int i = 2; i <= 5; i++) walk.sample(at(i), 60_500 + i * 1000L);
        assertTrue(walk.finished());
        assertEquals(5000, walk.elapsed(65_500));
    }

    @Test
    void steppingBackFromTheEndGoesAsFarAsAsked() {
        walk.configure(new Rules(3, false, 0, true, false, false));
        walk.start(at(5), true);
        walk.sample(at(5), 0);
        assertFalse(walk.move(-6));
        assertTrue(walk.finished());
        assertTrue(walk.move(-2));
        assertEquals(3, walk.target());
        walk.sample(at(4), 1);
        walk.sample(at(5), 2);
        assertTrue(walk.move(-1));
        assertEquals(4, walk.target());
    }

    @Test
    void directionRetainsLast() {
        walk.configure(new Rules(3, false, 2, true, true, true));
        walk.start(at(1), false);
        assertEquals(4, walk.target());
        walk.sample(at(5), 1);
        assertEquals(3, walk.target());
        walk.configure(LOOP);
        assertEquals(4, walk.behind());
        assertEquals(0, walk.target());
    }

    @Test
    void restoreIncludesPaceAndCounters() {
        walk.sample(at(2), 0);
        walk.sample(at(3), 1000);
        assertTrue(walk.stopsPerMinute(1000).isEmpty());
        walk.sample(at(4), 2000);
        var restored = new RouteWalker(ROUTE, LOOP);
        restored.restore(walk.snapshot());
        assertEquals(60, restored.stopsPerMinute(2000).orElseThrow());
        assertEquals(1, restored.skipped());
        assertEquals(3, restored.reached());
        assertEquals(4, restored.target());
        assertEquals(3, restored.behind());
    }

    @Test
    void jumpingBackToFirstDoesNotCompleteALap() {
        walk.sample(at(1), 0);
        walk.sample(at(2), 1000);
        assertTrue(walk.jump(10));
        assertEquals(Outcome.REACHED, walk.sample(at(1), 2000));
        assertEquals(0, walk.lap());
    }

    @Test
    void shortLoopDoesNotRepeatedlyReachSamePlace() {
        var pair = new RouteBook.Route("gem", "gem", ROUTE.stops().subList(0, 2));
        var shortWalk = new RouteWalker(pair, LOOP);
        shortWalk.sample(at(1), 0);
        assertEquals(Outcome.NONE, shortWalk.sample(at(1), 1000));
        assertEquals(1, shortWalk.reached());
    }
}
