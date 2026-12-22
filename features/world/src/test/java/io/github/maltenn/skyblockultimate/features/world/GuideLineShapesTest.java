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
        Vec3 start = GuideLineShapes.start(target, feet);
        assertEquals(new Vec3(.5, 71, 2), start);
        var shapes = new GuideLineShapes(42, false, true).draw(target, start);
        Vec3 end = new Vec3(.5, 40.5, 20.5);
        assertEquals(new Shape.Line(start, end, 42, false), shapes.getFirst());
        assertTrue(shapes.contains(new Shape.Outline(Box.block(0, 40, 20), 42, true, false)));
        assertTrue(shapes.contains(new Shape.Beam(end, 42)));
        assertTrue(shapes.contains(new Shape.Label(end.add(0, 1.5, 0), "vein", 42, false, true)));
    }

    @Test
    void column() {
        Target target = new Target(2, OptionalInt.empty(), 0, "");
        Vec3 start = GuideLineShapes.start(target, feet);
        assertEquals(new Vec3(1.5, 71, .5), start);
        var shapes = new GuideLineShapes(1, true, false).draw(target, start);
        assertEquals(2, shapes.size());
        assertEquals(new Shape.Line(start, new Vec3(2.5, 71, .5), 1, true), shapes.getFirst());
        assertEquals("2 0", ((Shape.Label) shapes.getLast()).text());
        assertTrue(new GuideLineShapes(1, true, true).draw(target, start)
                .contains(new Shape.Beam(new Vec3(2.5, 0, .5), 1)));
        assertEquals(feet.add(0, 1, 0), GuideLineShapes.start(new Target(0, OptionalInt.empty(), 0, ""), feet));
    }
}
