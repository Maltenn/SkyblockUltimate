package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class GuideLineShapesTest {
    private final Vec3 feet = new Vec3(.5, 70, .5);

    @Test
    void block() {
        Target target = new Target(0, OptionalInt.of(40), 20, "vein");
        var shapes = new GuideLineShapes(42, false, true).draw(target, 0);
        Vec3 end = new Vec3(.5, 40.5, 20.5);
        var line = new Shape.Guide(end, false, 42, false);
        assertEquals(line, shapes.getFirst());
        assertEquals(new Vec3(.5, 71, 2), line.start(feet));
        assertEquals(end, line.end(feet));
        assertTrue(shapes.contains(new Shape.Outline(Box.block(0, 40, 20), 42, true, false)));
        assertTrue(shapes.contains(new Shape.Beam(end, 42)));
        assertTrue(shapes.contains(new Shape.Label(end.add(0, 1.5, 0), "vein", 42, false, true)));
    }

    @Test
    void column() {
        Target target = new Target(2, OptionalInt.empty(), 0, "");
        var shapes = new GuideLineShapes(1, true, false).draw(target, 71);
        assertEquals(2, shapes.size());
        var line = assertInstanceOf(Shape.Guide.class, shapes.getFirst());
        assertTrue(line.throughWalls());
        assertEquals(new Vec3(1.5, 71, .5), line.start(feet));
        assertEquals(new Vec3(2.5, 75, .5), line.end(feet.add(0, 4, 0)));
        assertEquals("2 0", ((Shape.Label) shapes.getLast()).text());
        assertTrue(new GuideLineShapes(1, true, true).draw(target, 71)
                .contains(new Shape.Beam(new Vec3(2.5, 0, .5), 1)));
        assertEquals(feet.add(0, 1, 0), new Shape.Guide(new Vec3(.5, 0, .5), true, 1, false).start(feet));
    }
}
