package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.features.world.RouteShapes.Style;
import java.util.List;
import org.junit.jupiter.api.Test;

class RouteShapesTest {
    private final RouteBook.Route route = RouteWalkerTest.ROUTE;
    private final RouteWalker walk = new RouteWalker(route, RouteWalkerTest.LOOP);
    private final Style normal = new Style(1, 2, 3, 2, true, true, true, false, true, false);

    @Test
    void targetAndAhead() {
        var shapes = RouteShapes.active(route, walk, normal);
        var center = route.stops().getFirst().waypoint().center();
        assertTrue(shapes.contains(new Shape.Beam(center.add(0, 0.5, 0), 1)));
        assertTrue(shapes.contains(new Shape.Label(center.add(0, 1.5, 0), "10 · gem", 1, true, true)));
        assertEquals(3, shapes.stream().filter(Shape.Outline.class::isInstance).count());
        assertEquals(3, shapes.stream().filter(Shape.Label.class::isInstance).count());
    }

    @Test
    void behindAndOrderedSegments() {
        walk.sample(RouteWalkerTest.at(1), 0);
        var shapes = RouteShapes.active(route, walk, normal);
        assertTrue(shapes.stream().anyMatch(s -> s instanceof Shape.Outline o && o.argb() == 3));
        var lines = shapes.stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
        assertEquals(3, lines.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(route.stops().get(i).waypoint().center(), lines.get(i).from());
            assertEquals(route.stops().get(i + 1).waypoint().center(), lines.get(i).to());
        }
        var minimal = new Style(1, 2, 3, 0, false, false, false, false, false, false);
        var simple = RouteShapes.active(route, walk, minimal);
        assertFalse(simple.stream().anyMatch(Shape.Beam.class::isInstance));
        assertEquals(2, simple.size());
    }

    @Test
    void eyeHeightRelativeToFeetEvenWithoutAheadMarkers() {
        for (boolean sneak : List.of(true, false)) {
            var aim = new Style(1, 2, 3, 0, false, false, false, true, sneak, false);
            var line = (Shape.Line) RouteShapes.active(route, walk, aim).getLast();
            assertEquals(sneak ? 71.27 : 71.62, line.from().y(), 0.0001);
            assertEquals(route.stops().get(1).waypoint().center(), line.to());
        }
    }

    @Test
    void finishedAndInactive() {
        walk.configure(new RouteWalker.Rules(3, false, 0, false, false, false));
        walk.jump(50);
        walk.sample(RouteWalkerTest.at(5), 0);
        var done = RouteShapes.active(route, walk, normal);
        assertEquals(1, done.size());
        assertEquals("gem done", ((Shape.Label) done.getFirst()).text());
        var starts = RouteShapes.starts(List.of(route, route), normal);
        assertEquals(4, starts.size());
        assertEquals("gem · start · 5 stops", ((Shape.Label) starts.getLast()).text());
        assertFalse(starts.stream().anyMatch(Shape.Beam.class::isInstance));
    }
}
