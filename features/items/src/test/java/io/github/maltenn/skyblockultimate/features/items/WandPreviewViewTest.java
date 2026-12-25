package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class WandPreviewViewTest {
    private static final Vec3 CELL = new Vec3(1, 2, 3);
    private static final Vec3 TARGET = CELL.add(0, -1, 0);
    private static final FacePlane TWO = new FacePlane("stone", TARGET, "up",
            List.of(CELL, CELL.add(1, 0, 0)), false);

    private static Shape.Label label(String text) {
        return new Shape.Label(CELL.add(.5, .95, .5), text, 0xFFFFFFFF, false, false);
    }

    @Test
    void filledInsetDepthTestedBoxesAndLabel() {
        var shapes = WandPreviewView.draw(TWO, false, true, 50L, true, 35);
        assertEquals(3, shapes.size());
        for (int i = 0; i < 2; i++) {
            var p = TWO.cells().get(i);
            assertEquals(new Shape.Outline(new Box(p, p.add(1, 1, 1)).grow(-.04),
                    0x59739DFF, true, false), shapes.get(i));
        }
        assertEquals(label("2 blocks"), shapes.getLast());
    }

    @Test
    void independentSwitchesAndOpacity() {
        var one = new FacePlane("stone", TARGET, "up", List.of(CELL), false);
        assertEquals(List.of(label("1 block")), WandPreviewView.draw(one, false, false, 50L, true, 35));
        var boxes = WandPreviewView.draw(one, false, true, 50L, false, 80);
        assertEquals(1, boxes.size());
        assertEquals(0xCC739DFF, assertInstanceOf(Shape.Outline.class, boxes.getFirst()).argb());
        assertTrue(WandPreviewView.draw(one, false, false, 50L, false, 35).isEmpty());
    }

    @Test
    void partialOnlyShowsLimit() {
        var partial = new FacePlane("stone", TARGET, "up", TWO.cells(), true);
        assertEquals(List.of(label("241+ blocks")), WandPreviewView.draw(partial, false, true, 50L, true, 35));
        assertTrue(WandPreviewView.draw(partial, false, true, 50L, false, 35).isEmpty());
    }

    private static Box part(double y0, double y1) {
        return new Box(new Vec3(0, y0, 0), new Vec3(1, y1, 1));
    }

    private static List<Shape.Outline> outlines(FacePlane plane, boolean collect) {
        return WandPreviewView.draw(plane, collect, true, 50L, false, 35).stream().map(Shape.Outline.class::cast).toList();
    }

    @Test
    void realShapeOfSlabsStairsAndCarpets() {
        var slab = new FacePlane("slab", TARGET, "up", TWO.cells(), false, false, List.of(part(0, .5)));
        assertEquals(new Box(CELL, CELL.add(1, .5, 1)).grow(-.04), outlines(slab, false).getFirst().box());
        var stairs = new FacePlane("stairs", TARGET, "up", TWO.cells(), false, false,
                List.of(part(0, .5), new Box(new Vec3(0, .5, .5), new Vec3(1, 1, 1))));
        assertEquals(4, outlines(stairs, false).size());
        var carpet = new FacePlane("carpet", TARGET, "up", TWO.cells(), false, false, List.of(part(0, .0625)));
        var box = outlines(carpet, false).getFirst().box();
        assertTrue(box.max().y() > box.min().y());
    }

    @Test
    void manyPartsFallBackToOneBoxEach() {
        var cells = java.util.stream.IntStream.range(0, 200).mapToObj(i -> CELL.add(i, 0, 0)).toList();
        var parts = List.of(part(0, .25), part(.25, .5), part(.5, .75));
        var marks = outlines(new FacePlane("odd", TARGET, "up", cells, false, false, parts), false);
        assertEquals(200, marks.size());
        assertEquals(new Box(CELL, CELL.add(1, .75, 1)).grow(-.04), marks.getFirst().box());
    }

    @Test
    void coveredSaysThereMayBeMore() {
        var plane = new FacePlane("stone", TARGET, "up", List.of(CELL), false, true, List.of());
        assertEquals(List.of(label("1+ blocks")), WandPreviewView.draw(plane, false, false, 50L, true, 35));
    }

    @Test
    void collectingMarksAroundTheBlocks() {
        var marks = WandPreviewView.draw(new FacePlane("stone", TARGET, "south", List.of(CELL), false), true, true, 50L, true, 35);
        assertEquals(new Shape.Outline(new Box(CELL, CELL.add(1, 1, 1)).grow(.01), 0x59FF5555, true, false), marks.getFirst());
        assertEquals(1.3, ((Shape.Label) marks.getLast()).position().z() - CELL.z(), 1e-9);
    }

    @Test
    void aKnownStateBecomesOneTexturedGhost() {
        var known = TWO.withState("minecraft:oak_slab[type=top]");
        var marks = WandPreviewView.draw(known, false, true, 50L, false, 50);
        var ghost = assertInstanceOf(Shape.Ghost.class, marks.getFirst());
        assertEquals(1, marks.size());
        assertEquals("minecraft:oak_slab[type=top]", ghost.state());
        assertEquals(TWO.cells(), ghost.corners());
        assertEquals(.5, ghost.opacity());
        assertEquals(1, ghost.boxes().size());
        assertEquals(0x739DFF, ghost.argb() & 0xFFFFFF);
        var label = (Shape.Label) WandPreviewView.draw(known, false, true, 50L, true, 50).getLast();
        double off = label.position().distanceTo(TWO.cells().getFirst().add(.5, .5, .5));
        assertEquals(1.25, off, 1e-9, "in front of the ghost, not inside it");
        assertInstanceOf(Shape.Outline.class, WandPreviewView.draw(known, false, true, 0L, false, 50).getFirst());
        assertInstanceOf(Shape.Outline.class, WandPreviewView.draw(known, true, true, 50L, false, 50).getFirst());
    }
}
