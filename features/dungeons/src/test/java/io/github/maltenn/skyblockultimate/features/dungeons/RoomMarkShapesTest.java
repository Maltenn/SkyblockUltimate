package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomMarkShapesTest {
    private static final RoomMarkShapes.Options ALL = new RoomMarkShapes.Options(true, true, true, true, 32, false);

    @Test void rotatesIntegerCornersBeforeCentring() {
        var book = new RoomMarkBook();
        Vec3 local = new RoomFrame(-170, 90, -200, 90).toRelative(RoomMark.block(new Vec3(-176.2, 70.4, -195.3)));
        book.learn("Altar", "chest", local, new HashSet<>(), true);
        var blocks = List.of(new Vec3(4, -20, 7), new Vec3(-7, -20, 4),
                new Vec3(-4, -20, -7), new Vec3(7, -20, -4));
        for (int i = 0; i < 4; i++) {
            var frame = new RoomFrame(0, 0, 0, i * 90);
            var p = blocks.get(i);
            var shapes = RoomMarkShapes.draw(book.all(), frame, p, ALL, Set.of(), false, m -> true, null);
            assertEquals(2, shapes.size());
            var box = assertInstanceOf(Shape.Outline.class, shapes.getFirst());
            assertEquals(p, box.box().min());
            assertFalse(box.filled());
            assertFalse(box.throughWalls());
            var label = assertInstanceOf(Shape.Label.class, shapes.getLast());
            assertEquals(p.add(.5, 1.25, .5), label.position());
            assertEquals("Chest", label.text());
            assertFalse(label.throughWalls());
        }
    }

    @Test void filtersAndApproximateBox() {
        var frame = new RoomFrame(0, 0, 0, 0);
        var feet = new Vec3(0, 0, 0);
        var bat = new RoomMark("Altar", "bat", 1, 0, 0, "", 2, "learned");
        var list = List.of(bat, new RoomMark("Altar", "mark", 2, 0, 0, "", 0, "own"),
                new RoomMark("Altar", "item", 3, 0, 0, "", 1, "learned"),
                new RoomMark("Altar", "mark", 33, 0, 0, "far", 0, "own"));
        assertEquals(3, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(), false, m -> true, null).size());
        assertEquals(1, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(bat.spot()), false, m -> true, null).size());
        assertEquals(1, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(), true, m -> true, null).size());
        var options = new RoomMarkShapes.Options(false, true, false, true, 32, false);
        var result = RoomMarkShapes.draw(list, frame, feet, options, Set.of(), false, m -> true, null);
        assertEquals(1, result.size());
        assertEquals(1.2, ((Shape.Outline) result.getFirst()).box().min().x());
        assertTrue(RoomMarkShapes.draw(list, frame, feet,
                new RoomMarkShapes.Options(false, false, true, true, 32, false), Set.of(), false, m -> true, null).isEmpty());
    }

    private static List<Shape> one(RoomMark m, boolean warping, Vec3 feet) {
        return RoomMarkShapes.draw(List.of(m), new RoomFrame(0, 0, 0, 0), feet,
                new RoomMarkShapes.Options(true, true, true, true, 32, warping), Set.of(), false, x -> true, null);
    }

    @Test void warpSpotsStandOutOnlyWhileUsable() {
        var warp = new RoomMark("Altar", RoomMark.WARP, 0, 0, 0, "Ledge", 0, "own");
        var idle = one(warp, false, new Vec3(5, 0, 0));
        assertEquals(1, idle.size());
        var small = ((Shape.Outline) idle.getFirst()).box();
        assertEquals(.5, small.max().x() - small.min().x(), 1e-9);
        assertTrue(small.min().y() > 1 && small.max().y() < 1.1, "a tile on top of the block");
        assertTrue(one(warp, false, new Vec3(50, 0, 0)).isEmpty());
        var ready = one(warp, true, new Vec3(50, 0, 0));
        assertEquals(new Box(new Vec3(0, 0, 0), new Vec3(1, 1, 1)), ((Shape.Outline) ready.getFirst()).box());
        assertTrue(((Shape.Label) ready.getLast()).showDistance());
        assertTrue(ready.stream().noneMatch(s -> s instanceof Shape.Outline o && o.throughWalls()
                || s instanceof Shape.Label l && l.throughWalls()));
        assertTrue(one(warp, true, new Vec3(70, 0, 0)).isEmpty());
        assertEquals(1, one(new RoomMark("Altar", "mark", 0, 0, 0, "", 0, "own"), true, new Vec3(5, 0, 0)).size());
    }

    @Test void looksAndHiddenPacks() {
        var mark = new RoomMark("Altar", "mark", 0, 0, 0, "", 0, "own")
                .looking(new RoomMarkLook(0x123456, "box", "large"));
        var box = (Shape.Outline) one(mark, false, new Vec3(0, 0, 0)).getFirst();
        assertEquals(0xff123456, box.argb());
        assertTrue(box.filled());
        assertEquals(new Vec3(-.25, -.25, -.25), box.box().min());
        var name = one(mark.looking(new RoomMarkLook(-1, "name", "")), false, new Vec3(0, 0, 0));
        assertEquals("Note", ((Shape.Label) name.getFirst()).text());
        assertTrue(RoomMarkShapes.draw(List.of(mark), new RoomFrame(0, 0, 0, 0), new Vec3(0, 0, 0), ALL, Set.of(), false,
                x -> false, null).isEmpty());
        // A placed chest hides once taken and stands in for the learned one.
        var chest = mark.as("chest");
        var both = List.of(chest, new RoomMark("Altar", "chest", 0, 0, 0, "", 3, "learned"));
        assertEquals(2, RoomMarkShapes.draw(both, new RoomFrame(0, 0, 0, 0), new Vec3(0, 0, 0), ALL, Set.of(), false, x -> true, null).size());
        assertTrue(RoomMarkShapes.draw(both, new RoomFrame(0, 0, 0, 0), new Vec3(0, 0, 0), ALL, Set.of(chest.spot()), false, x -> true, null).isEmpty());
    }
}
