package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsZone.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.List;
import org.junit.jupiter.api.Test;

class ZoneLinesTest {
    private final ZoneMap map = new ZoneMap();

    private ZoneLines.Key key(Vec3 feet) {
        return ZoneLines.key(feet, JUNGLE, map.version(), 0, map.borders(feet, JUNGLE), 16);
    }

    @Test void clippedDepthTestedPatch() {
        Vec3 feet = new Vec3(508, 100, 400);
        assertEquals(key(feet), key(feet.add(.1, .1, .1)));
        var shapes = ZoneLines.draw(key(feet), true);
        assertEquals(15, shapes.size());
        for (var shape : shapes) {
            if (shape instanceof Shape.Line line) {
                assertFalse(line.throughWalls());
                for (var p : List.of(line.from(), line.to())) {
                    assertEquals(512.95, p.x(), .001);
                    assertTrue(Math.abs(p.y() - 100) <= 8 && Math.abs(p.z() - 400) <= 16);
                }
            } else assertFalse(assertInstanceOf(Shape.Label.class, shape).throughWalls());
        }
        assertEquals(0, ZoneLines.step(17, 16));
        for (int i = 1; i <= 4; i++) assertEquals(i, ZoneLines.step(20 - i * 4, 16));
    }

    @Test void cornerAndFloor() {
        map.load("west|510|508;east|517|519;north|510|508;south|517|519");
        var shapes = ZoneLines.draw(key(new Vec3(508, 66, 508)), true);
        assertTrue(shapes.size() <= 96);
        assertEquals(5, shapes.stream().filter(Shape.Label.class::isInstance).count());
        for (var shape : shapes) {
            if (shape instanceof Shape.Label label) assertFalse(label.throughWalls());
            else {
                var line = assertInstanceOf(Shape.Line.class, shape);
                assertFalse(line.throughWalls());
                for (var p : List.of(line.from(), line.to())) {
                    if (line.from().y() == 64.05 && line.to().y() == 64.05) {
                        assertTrue(p.x() <= 509 || p.z() <= 509);
                    }
                    assertTrue(p.y() >= 64 && p.x() <= 513 && p.z() <= 513);
                }
            }
        }
        Vec3 below = new Vec3(400, 60, 400);
        var floor = ZoneLines.draw(ZoneLines.key(below, MAGMA, 0, 0, map.borders(below, MAGMA), 48), false);
        assertEquals(18, floor.size());
        for (var shape : floor) assertEquals(63.95, ((Shape.Line) shape).from().y(), .001);
    }

    @Test void softPlanesAreOptionalAndStayInsideTheCut() {
        map.load("west|510|508;east|517|519;north|510|508;south|517|519");
        var key = key(new Vec3(508, 66, 508));
        assertTrue(ZoneLines.draw(key, true).stream().noneMatch(Shape.Quad.class::isInstance));
        var quads = ZoneLines.draw(key, true, true).stream().filter(Shape.Quad.class::isInstance)
                .map(Shape.Quad.class::cast).toList();
        assertFalse(quads.isEmpty());
        int strongest = 0, weakest = 255;
        for (var quad : quads) {
            int alpha = quad.argb() >>> 24;
            strongest = Math.max(strongest, alpha);
            weakest = Math.min(weakest, alpha);
            for (var p : List.of(quad.a(), quad.b(), quad.c(), quad.d())) {
                assertTrue(p.y() >= 64 && p.x() <= 513 && p.z() <= 513);
            }
            if (quad.a().y() == quad.c().y()) {
                assertTrue((quad.a().x() + quad.c().x()) / 2 <= 509 || (quad.a().z() + quad.c().z()) / 2 <= 509);
            }
        }
        assertTrue(strongest <= 72 && strongest > weakest * 3, strongest + " to " + weakest);
    }
}
