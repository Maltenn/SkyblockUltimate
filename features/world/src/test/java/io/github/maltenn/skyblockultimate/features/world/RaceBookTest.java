package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RaceBookTest {
    private final Vec3 start = new Vec3(.5, 70, .5);
    private final RouteBook.Route route = RouteBook.from(List.of(
            new Waypoint("Race Test 1", 0, 69, 0, -1), new Waypoint("Race Test 2", 40, 69, 0, -1))).getFirst();
    private final RaceBook.Best best = new RaceBook.Best(15000, route.version(), Map.of(1, 14500L));

    private List<RaceRecorder.Point> points(int step) {
        var recorder = new RaceRecorder();
        for (int i = 0; i <= 5; i++) recorder.sample(new Vec3(i * step, 70, 0), i * 2000, 6);
        return recorder.points();
    }

    @Test
    void routeVersionIsTheSameInEveryGame() {
        int expected = "race test".hashCode();
        for (int part : new int[] {1, 0, 69, 0, 2, 40, 69, 0}) expected = 31 * expected + part;
        assertEquals("race test", route.key());
        assertEquals(expected, route.version(), "saved, so only text and numbers may count");
        var marked = new RouteBook.Route(route.key(), route.name(), route.stops().stream().map(stop -> {
            var at = stop.waypoint();
            return new RouteBook.Stop(stop.number(),
                    new Waypoint(at.name(), at.x(), at.y(), at.z(), 0xFF00FF00, Waypoint.Mark.BEAM));
        }).toList());
        assertEquals(route.version(), marked.version(), "a new look keeps the best splits");
    }

    @Test
    void timerAndFinishEvidence() {
        var run = RaceBook.start(500, start, best);
        run.split(1, 14100);
        assertEquals(-400L, run.delta());
        assertFalse(run.finished(15000, start, route, false, 6));
        assertTrue(run.finished(15000, start, route, true, 6));
        assertTrue(run.finished(15000, new Vec3(37, 70, 0), route, false, 6));
        assertFalse(run.finished(9999, new Vec3(37, 70, 0), null, false, 6));
        assertFalse(run.finished(10000, new Vec3(29, 70, 0), null, false, 6));
        assertTrue(run.finished(10000, new Vec3(37, 70, 0), null, false, 6));
        var result = run.finish(14200, route, points(8), 6, true, false);
        assertTrue(result.best());
        assertTrue(result.learn());
        assertEquals(-800, result.delta());
    }

    @Test
    void learnOnlyCleanMatchingImprovementsUnlessForced() {
        var first = RaceBook.start(0, start, RaceBook.Best.NONE);
        var result = first.finish(15000, null, points(8), 6, true, false);
        assertTrue(result.learn());
        assertEquals(6, first.resultBest(result, route, points(8)).splits().size());
        assertFalse(RaceBook.start(0, start, best).finish(16000, route, points(8), 6, true, false).learn());
        assertFalse(RaceBook.start(0, start, best).finish(13000, route, points(6), 6, true, false).learn());
        assertTrue(RaceBook.start(0, start, best).finish(16000, route, points(6), 6, false, true).learn());
        assertFalse(RaceBook.start(0, start, best).finish(10000, route, List.of(), 6, true, false).learn());
        assertTrue(best.forRoute(null).splits().isEmpty());
        assertEquals(15000, best.forRoute(null).millis());
    }

    @Test
    void explicitResultCancelAndPartial() {
        var partial = RaceBook.start(3001, start, best);
        assertTrue(partial.partial());
        var result = partial.finish(12000, route, points(8), 6, true, true);
        assertFalse(result.best());
        assertFalse(result.learn());
        var run = RaceBook.start(0, start, best);
        assertFalse(run.cancel(3000).finished());
        assertFalse(run.finish(4000, null, List.of(), 6, true, false).finished());
        assertTrue(RaceBook.start(0, start, best).finish(4000, null, List.of(), 6, false, false).best());
        assertEquals("Race A Very Long Name With", Races.group("A Very Long Name With More Words"));
    }
}
