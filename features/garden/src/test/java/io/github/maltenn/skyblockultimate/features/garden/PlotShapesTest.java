package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Shape.Label;
import io.github.maltenn.skyblockultimate.api.world.Shape.Outline;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.PlotShapes.View;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlotShapesTest {
    private final PlotBook book = new PlotBook();

    private List<Shape> draw(double x, double z, String borders, String labels) {
        View view = new View(borders, 6, 12, labels, true, true, true, 0xff5599ff, 0xffffaa00, 0xff777777);
        return PlotShapes.draw(book, book.at(x, z), view, 66, x, z);
    }

    @Test
    void wallGeometryAndNeighbour() {
        assertTrue(draw(-96, 0, "edge", "off").isEmpty());
        assertTrue(draw(0, 0, "edge", "off").isEmpty());
        assertTrue(draw(250, 0, "edge", "off").isEmpty());
        var shapes = draw(-53, 5, "edge", "off");
        assertEquals(3, shapes.size());
        var wall = (Outline) shapes.getFirst();
        assertTrue(wall.filled());
        assertFalse(wall.throughWalls());
        assertEquals(0.05, wall.box().max().x() - wall.box().min().x(), 1e-8);
        assertEquals(96, wall.box().max().z() - wall.box().min().z());
        assertEquals(66, wall.box().min().y());
        assertEquals(78, wall.box().max().y());
        assertEquals(new Outline(wall.box(), 0xffffaa00, false, false), shapes.get(1));
        assertEquals(new Label(new Vec3(-48, 69, 4), "Barn", 0xffffaa00, false, false), shapes.getLast());
        assertEquals(5, draw(-53, 45, "edge", "off").size());
        assertEquals(2, draw(-239, 0, "edge", "off").size());
        assertEquals(4, draw(-53, 5, "current", "off").size());
        book.learnHere("Beans", -96, 0);
        assertEquals("2 · Beans", ((Label) draw(-149, 0, "edge", "off").getLast()).text());
    }

    @Test
    void fourIncreasingSteps() {
        List<Integer> changes = new ArrayList<>();
        for (double d = 6; d >= 0; d -= 0.125) {
            var wall = (Outline) draw(-144 + d, 0, "edge", "off").getFirst();
            int alpha = wall.argb() >>> 24;
            if (changes.isEmpty() || changes.getLast() != alpha) changes.add(alpha);
        }
        assertEquals(List.of(63, 127, 191, 255), changes);
    }

    @Test
    void outlinesLabelsAndDepth() {
        book.readMenu("Configure Plots", PlotBookTest.capture().items());
        var outlines = draw(-96, 0, "all", "off").stream().map(Outline.class::cast).toList();
        assertEquals(24, outlines.size());
        assertEquals(5, outlines.stream().filter(o -> o.argb() == 0xff777777).count());
        assertEquals(23, outlines.stream().filter(Outline::throughWalls).count());
        assertEquals(4, draw(-192, -192, "off", "nearby").size());
        assertEquals(8, draw(-96, 0, "off", "nearby").size());
        assertEquals(List.of(new Label(new Vec3(192, 70, 0), "Plot 11 · Potato Farm", 0xff5599ff, false, false)),
                draw(192, 0, "off", "current"));
        var labels = draw(-96, -96, "off", "all").stream().map(Label.class::cast).toList();
        assertEquals(24, labels.size());
        assertEquals(23, labels.stream().filter(l -> l.throughWalls() && l.showDistance()).count());
        assertTrue(labels.stream().anyMatch(l -> l.text().startsWith("Plot 5 · CLEARED") && !l.showDistance()));
        assertTrue(labels.stream().anyMatch(l -> l.text().equals("Plot 1 · Greenhouse")));
        assertTrue(labels.stream().anyMatch(l -> l.text().equals("Plot 21 · Locked")));
    }

    @Test
    void maximumRangeAndStableAnchors() {
        var view = new View("all", 48, 12, "all", false, true, true, 0xff5599ff, 0xffffaa00, 0xff777777);
        var shapes = PlotShapes.draw(book, book.at(-96, 0), view, 66, -96, 0);
        assertEquals(53, shapes.size());
        var here = book.at(-53, 0).orElseThrow();
        var box = PlotGrid.bounds(here.cell(), 66, 12);
        long key = PlotShapes.wallKey(here, box, view, -53, 4);
        assertEquals(key, PlotShapes.wallKey(here, box, view, -52, 5));
        assertNotEquals(key, PlotShapes.wallKey(here, box, view, -52, 7));
    }

    @Test
    void colors() {
        assertEquals(0xff5599ff, ColorCode.of("broken", PlotBorders.COLOR));
        assertEquals(0xffabcdef, ColorCode.of("abcdef", PlotBorders.COLOR));
        assertEquals(0x80223344, ColorCode.of("80223344", PlotBorders.COLOR));
    }

    @Test
    void buildLimitOnlyWithAFullOutline() {
        for (String borders : List.of("edge", "off", "current", "all")) {
            var view = new View(borders, 6, 12, "off", false, true, false, 0xff5599ff, 0xffffaa00, 0xff777777, true);
            var line = PlotShapes.draw(book, book.at(-96, 0), view, 66, -96, 0).stream().map(Outline.class::cast)
                    .filter(o -> o.argb() == PlotShapes.LIMIT_COLOR).toList();
            assertEquals(borders.equals("current") || borders.equals("all") ? 1 : 0, line.size(), borders);
            if (line.isEmpty()) continue;
            assertEquals(77, line.getFirst().box().min().y());
            assertEquals(77, line.getFirst().box().max().y());
            assertFalse(line.getFirst().throughWalls());
        }
    }
}
