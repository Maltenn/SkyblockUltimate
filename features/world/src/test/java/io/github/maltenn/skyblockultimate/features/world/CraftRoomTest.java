package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CraftRoomTest {
    private static final Vec3 FEET = new Vec3(-111, 54, -110);

    @Test
    void edgesAndReflection() {
        var low = new Vec3(-117, 51, -128);
        var high = new Vec3(-108, 58, -106);
        assertTrue(CraftRoom.inside(low));
        assertTrue(CraftRoom.inside(high));
        assertFalse(CraftRoom.inside(null));
        assertFalse(CraftRoom.inside(low.add(-.01, 0, 0)));
        assertFalse(CraftRoom.inside(low.add(0, -.01, 0)));
        assertFalse(CraftRoom.inside(low.add(0, 0, -.01)));
        assertFalse(CraftRoom.inside(high.add(.01, 0, 0)));
        assertFalse(CraftRoom.inside(high.add(0, .01, 0)));
        assertFalse(CraftRoom.inside(high.add(0, 0, .01)));
        var box = new Box(new Vec3(-111, 53, -120), new Vec3(-110.4, 54, -119.4));
        assertEquals(new Box(new Vec3(-111, 53, -113.6), new Vec3(-110.4, 54, -113)), CraftRoom.reflect(box));
    }

    private BodySeen body(int id, String type, double z) {
        var p = new Vec3(-111, 54, z);
        return new BodySeen(id, "minecraft:" + type, "", p, Box.around(p, .6, 1),
                OptionalDouble.of(44.7), OptionalDouble.empty());
    }

    @Test
    void filtersAndCapsByDistance() {
        var bodies = new ArrayList<BodySeen>();
        bodies.add(body(20, "slime", -116.49));
        bodies.add(body(21, "zombie", -129));
        bodies.add(body(22, "spider", -117));
        for (int i = 18; i >= 0; i--) bodies.add(body(i, "slime", -116.5 - i * .5));
        var marks = CraftRoom.marks(FEET, bodies, List.of(), true, false);
        assertEquals(16, marks.size());
        for (int i = 0; i < 16; i++) assertEquals(i, marks.get(i).id());
        assertEquals("Slime", marks.getFirst().label());
    }

    @Test
    void labelsAndChangeKeys() {
        var spider = body(1, "cave_spider", -120);
        var bodies = List.of(spider);
        var tag = new Mob(1, "Tiny", OptionalInt.empty(), OptionalLong.of(98), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), spider.position(), Optional.empty());
        var mark = CraftRoom.marks(FEET, bodies, List.of(tag), true, true).getFirst();
        assertEquals("Tiny · 98❤", mark.label());
        assertEquals("98❤", CraftRoom.marks(FEET, bodies, List.of(tag), false, true).getFirst().label());
        var fallback = CraftRoom.marks(FEET, bodies, List.of(), true, true).getFirst();
        assertEquals("Cave Spider · 45❤", fallback.label());
        assertNotEquals(mark.key(), fallback.key());
        assertEquals(fallback.key(), CraftRoom.marks(FEET, List.of(body(1, "cave_spider", -120.01)),
                List.of(), true, true).getFirst().key());
        var shapes = new ArrayList<Shape>();
        CraftRoom.marks(FEET, bodies, List.of(tag), false, false).getFirst().draw(shapes);
        assertEquals(List.of(new Shape.Outline(mark.box(), 0xC055D8F0, false, false)), shapes);
        var unknown = new BodySeen(2, spider.type(), "", spider.position(), spider.box());
        assertEquals("", CraftRoom.marks(FEET, List.of(unknown), List.of(tag), false, true).getFirst().label());
    }
}
