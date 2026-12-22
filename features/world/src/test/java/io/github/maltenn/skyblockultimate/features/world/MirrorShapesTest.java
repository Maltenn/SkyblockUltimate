package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Shape;

class MirrorShapesTest {
    @Test void depthAndLookAhead() {
        var route = MirrorBook.parse("lava_maze:0,64,0;2,64,0;4,64,0").route(MirrorRoom.LAVA_MAZE).orElseThrow();
        var walker = new RouteWalker(route, new RouteWalker.Rules(2, false, 3, true, false, false));
        var style = new MirrorShapes.Style(1, 2, 3, true);
        var shapes = MirrorShapes.active(route, walker, style);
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
        });
        assertEquals(2, MirrorShapes.start(route, style).size());
        assertEquals(2, MirrorShapes.active(route, walker, new MirrorShapes.Style(1, 2, 0, true)).size());
        assertEquals(4, MirrorShapes.active(route, walker, new MirrorShapes.Style(1, 2, 2, false)).size());
    }
}
