package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RouteToolsTest {
    private static Waypoint point(int x, int z) {
        return new Waypoint(x + "/" + z, x, 0, z, -1);
    }

    @Test
    void crossingSquareAndBestLoop() {
        var a = point(0, 0);
        var b = point(10, 0);
        var c = point(10, 10);
        var d = point(0, 10);
        var loop = RouteTools.optimize(List.of(a, c, b, d), 1);
        assertEquals(20 + 20 * Math.sqrt(2), loop.before(), 1e-9);
        assertEquals(40, loop.after());
        assertEquals(a, loop.points().getFirst());
        assertFalse(RouteTools.optimize(List.of(a, b, c, d), 1).shorter());
    }

    @Test
    void nearestOrderOnlyImprovesByCuttingClosingEdge() {
        var a = point(0, 0);
        var b = point(1, 0);
        var c = point(0, 2);
        var d = point(4, 2);
        var loop = RouteTools.optimize(List.of(a, b, c, d), 1);
        assertEquals(List.of(a, b, d, c), loop.points());
        assertEquals(7 + Math.sqrt(13), loop.after(), 1e-9);
        assertFalse(loop.limited());
    }

    @Test
    void heightAffectsSearchAndBothLengths() {
        var a = point(0, 0);
        var b = new Waypoint("b", 0, 4, 0, 1);
        var c = new Waypoint("c", 3, 4, 0, 2);
        var d = point(3, 0);
        assertEquals(20, RouteTools.optimize(List.of(a, b), 2.5).before());
        assertFalse(RouteTools.optimize(List.of(a, b), 2.5).shorter());
        var crossed = List.of(a, c, b, d);
        assertEquals(14, RouteTools.optimize(crossed, 1).after());
        assertEquals(26, RouteTools.optimize(crossed, 2.5).after());
        assertEquals(6, RouteTools.optimize(crossed, 0).after());
    }

    @Test
    void duplicatesRemainDistinct() {
        var copy = new Waypoint("copy", 0, 0, 0, 4, Waypoint.Mark.BOX);
        var source = List.of(point(0, 0), point(3, 4), copy, point(6, 8));
        var loop = RouteTools.optimize(source, 1);
        assertEquals(20, loop.after());
        assertEquals(new HashSet<>(source), new HashSet<>(loop.points()));
    }

    @Test
    void groupsIncludeLastPointAndKeepFirstStyle() {
        var source = List.of(point(1, 0), point(2, 0),
                new Waypoint("third", 3, -10, -3, 9, Waypoint.Mark.NAME), point(4, 0), point(20, 0));
        var result = RouteTools.structure(source, 2);
        assertEquals(2, result.getFirst().x());
        assertEquals(new Waypoint("third", 9, -3, -1, 9, Waypoint.Mark.NAME), result.getLast());
        for (int n : new int[]{-1, 0, 1, 5, 6})
            assertThrows(IllegalArgumentException.class, () -> RouteTools.structure(source, n));
    }

    @Test
    void boundedAndRepeatableAtMaximumSize() {
        var random = new Random(33);
        var source = IntStream.range(0, 999).mapToObj(i -> new Waypoint("Vein " + (i + 1),
                random.nextInt(500), random.nextInt(90), random.nextInt(500), i)).toList();
        var loop = assertTimeout(Duration.ofMillis(250), () -> RouteTools.optimize(source, 1));
        assertTrue(loop.shorter());
        assertTrue(loop.limited());
        assertEquals(loop, RouteTools.optimize(source, 1));
        assertEquals(new HashSet<>(source), new HashSet<>(loop.points()));
        assertEquals(998, RouteTools.structure(source, 998).size());
        String name = RouteTools.freeName(source, "x".repeat(30), "short");
        assertEquals(32, (name + " 999").length());
    }
}
