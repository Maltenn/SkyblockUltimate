package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomMarkShapesTest {
    private static final RoomMarkShapes.Options ALL = new RoomMarkShapes.Options(true, true, true, true, 32);

    @Test void rotatesIntegerCornersBeforeCentring() {
        var book = new RoomMarkBook();
        Vec3 local = new RoomFrame(-170, 90, -200, 90).toRelative(RoomMark.block(new Vec3(-176.2, 70.4, -195.3)));
        book.learn("Altar", "chest", local, new HashSet<>(), true);
        var blocks = List.of(new Vec3(4, -20, 7), new Vec3(-7, -20, 4),
                new Vec3(-4, -20, -7), new Vec3(7, -20, -4));
        for (int i = 0; i < 4; i++) {
            var frame = new RoomFrame(0, 0, 0, i * 90);
            var p = blocks.get(i);
            var shapes = RoomMarkShapes.draw(book.all(), frame, p, ALL, Set.of(), false);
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
        assertEquals(3, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(), false).size());
        assertEquals(1, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(bat.spot()), false).size());
        assertEquals(1, RoomMarkShapes.draw(list, frame, feet, ALL, Set.of(), true).size());
        var options = new RoomMarkShapes.Options(false, true, false, true, 32);
        var result = RoomMarkShapes.draw(list, frame, feet, options, Set.of(), false);
        assertEquals(1, result.size());
        assertEquals(1.2, ((Shape.Outline) result.getFirst()).box().min().x());
        assertTrue(RoomMarkShapes.draw(list, frame, feet,
                new RoomMarkShapes.Options(false, false, true, true, 32), Set.of(), false).isEmpty());
    }
}
