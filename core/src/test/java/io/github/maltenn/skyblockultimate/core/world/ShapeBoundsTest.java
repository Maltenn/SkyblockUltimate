package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShapeBoundsTest {
    private final ShapeBounds bounds = new ShapeBounds();

    private void holds(Shape shape, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        assertTrue(bounds.of(shape, MarkerLook.KEEP));
        assertTrue(bounds.minX < minX && bounds.minY < minY && bounds.minZ < minZ, shape.toString());
        assertTrue(bounds.maxX > maxX && bounds.maxY > maxY && bounds.maxZ > maxZ, shape.toString());
    }

    @Test
    void everyPlacedShapeFitsInsideItsRoom() {
        var a = new Vec3(10, 70, 0);
        var b = new Vec3(12, 71, -3);
        holds(new Shape.Outline(new Box(new Vec3(10, 70, -3), new Vec3(12, 71, 0)), -1, true, false), 10, 70, -3, 12, 71, 0);
        holds(new Shape.Line(a, b, -1, false), 10, 70, -3, 12, 71, 0);
        holds(new Shape.Round(a, 5, -1, true), 5, 65, -5, 15, 75, 5);
        holds(new Shape.Round(a, 5, -1, false), 5, 70, -5, 15, 70, 5);
        holds(new Shape.Beam(a, -1), 9.75, 70, -.25, 10.25, 320, .25);
        holds(new Shape.Quad(a, b, new Vec3(11, 60, 4), a, -1), 10, 60, -3, 12, 71, 4);
        holds(new Shape.Ghost("stone", List.of(a, b), 1, List.of(new Box(new Vec3(0, 0, 0), new Vec3(1, 1, 1))), -1),
                10, 70, -3, 13, 72, 1);
        holds(new Shape.GhostHead("a".repeat(64), List.of(a, b), 1, -1), 10.25, 70, -2.75, 12.75, 71.5, .75);
        var from = new Box(a, a.add(1, 1, 1));
        var to = new Box(b, b.add(1, 1, 1));
        holds(new Shape.Slide(from, to, 0, 200, -1, false), 10, 70, -3, 13, 72, 1);
    }

    @Test
    void aLongFarLabelHasRoomForItsLetters() {
        // 64 blocks away one font pixel is .32 * 8 / 16 = .16 blocks, so 30 letters of six pixels are 28.8 wide.
        holds(new Shape.Label(new Vec3(64, 0, 0), "a".repeat(30), -1, true, true), 64 - 14.4, -1, -14.4, 64 + 14.4, 1, 14.4);
        holds(new Shape.Icon("HYPERION", "a".repeat(30), new Shape.Label(new Vec3(64, 0, 0), "a", -1, false, true)),
                64 - 14.4, -1, -14.4, 64 + 14.4, 1, 14.4);
    }

    @Test
    void theRoomIsRelativeToTheCamera() {
        bounds.from(10, 70, 0);
        assertTrue(bounds.of(new Shape.Line(new Vec3(10, 70, 5), new Vec3(10, 70, 5), -1, false), MarkerLook.KEEP));
        assertEquals(0, (bounds.minX + bounds.maxX) / 2, 1e-9);
        assertEquals(5, (bounds.minZ + bounds.maxZ) / 2, 1e-9);
    }

    @Test
    void whatStartsAtThePlayerIsAlwaysDrawn() {
        assertFalse(bounds.of(new Shape.Lead(new Vec3(0, 0, 0), -1), MarkerLook.KEEP));
        assertFalse(bounds.of(new Shape.Guide(new Vec3(0, 0, 0), true, -1, false), MarkerLook.KEEP));
        assertFalse(bounds.of(new Shape.Tag(1, 1, "a", -1), MarkerLook.KEEP), "it moves with its entity");
        assertFalse(bounds.of(new Shape.Arc(List.of(0.0, 1.0), 1, -1), MarkerLook.KEEP));
        assertFalse(bounds.of(new Shape.Ghost("stone", List.of(), 1, List.of(), -1), MarkerLook.KEEP));
    }
}
