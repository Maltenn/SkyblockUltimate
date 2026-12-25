package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.Map;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

class MirrorShapesTest {
    @Test void boundsHoldTheWholeRoute() {
        var route = MirrorBook.parse("lava_maze:0,64,0;2,70,-9").route(MirrorRoom.LAVA_MAZE).orElseThrow();
        var box = MirrorShapes.bounds(route);
        for (var stop : route.stops()) assertTrue(box.grow(-7).contains(stop.waypoint().center()));
        assertFalse(box.contains(new Vec3(1, 64, 20)));
    }

    private static MirrorWay way(RouteBook.Route route, MirrorCatalog.Layout layout) {
        return new MirrorWay(route, layout, false, "");
    }

    @Test void shortcutOnlyFromItsPlatform() {
        var route = MirrorBook.parse("upside_down:0,64,0;4,64,0;8,64,0;8,64,4").route(MirrorRoom.UPSIDE_DOWN).orElseThrow();
        var way = way(route, new MirrorCatalog.Layout(2, Map.of(1, 4)));
        var walker = new RouteWalker(route, new RouteWalker.Rules(2, false, 3, true, false, false));
        var style = new MirrorShapes.Style(1, 2, 0, true, true);
        assertEquals(2, MirrorShapes.active(way, walker, style).size());
        walker.sample(way.local(new Vec3(1, 65, 1)), 0);
        var shapes = MirrorShapes.active(way, walker, style);
        assertEquals(4, shapes.size());
        assertEquals(new Box(new Vec3(8, 64, 4), new Vec3(10, 65, 6)), ((Shape.Outline) shapes.get(2)).box());
        assertEquals(2, MirrorShapes.active(way, walker, new MirrorShapes.Style(1, 2, 0, true, false)).size());
        walker.sample(way.local(new Vec3(5, 65, 1)), 1);
        assertEquals(2, MirrorShapes.active(way, walker, style).size());
    }

    @Test void depthAndLookAhead() {
        var route = MirrorBook.parse("lava_maze:0,64,0;2,64,0;4,64,0").route(MirrorRoom.LAVA_MAZE).orElseThrow();
        var way = way(route, MirrorCatalog.Layout.PLAIN);
        var walker = new RouteWalker(route, new RouteWalker.Rules(2, false, 3, true, false, false));
        var style = new MirrorShapes.Style(1, 2, 3, true, true);
        var shapes = MirrorShapes.active(way, walker, style);
        assertEquals(6, shapes.size());
        assertEquals(2, shapes.stream().filter(Shape.Line.class::isInstance).count());
        for (var shape : shapes) assertFalse(switch (shape) {
            case Shape.Label label -> label.throughWalls();
            case Shape.Line line -> line.throughWalls();
            case Shape.Outline outline -> outline.throughWalls();
            case Shape.Beam ignored -> true;
            case Shape.Round ignored -> false;
            case Shape.Arc ignored -> false;
            case Shape.Lead ignored -> false;
            case Shape.Icon ignored -> false;
            case Shape.Guide ignored -> false;
            case Shape.Quad ignored -> false;
            case Shape.Ghost ignored -> false;
            case Shape.GhostHead ignored -> false;
            case Shape.Slide ignored -> false;
            case Shape.Bar ignored -> false;
            case Shape.Tag ignored -> false;
        });
        assertEquals(2, MirrorShapes.start(way, style).size());
        assertEquals(2, MirrorShapes.active(way, walker, new MirrorShapes.Style(1, 2, 0, true, true)).size());
        assertEquals(4, MirrorShapes.active(way, walker, new MirrorShapes.Style(1, 2, 2, false, true)).size());
    }
}
