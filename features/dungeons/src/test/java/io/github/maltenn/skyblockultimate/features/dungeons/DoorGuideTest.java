package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorGuide.Options;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.KeyStands.KeyStand;

class DoorGuideTest {
    private final Vec3 feet = new Vec3(0, 64, 0);
    private final Door red = new Door(BLOOD, Box.block(1, 64, 0));
    private final Door coal = new Door(WITHER, Box.block(5, 64, 0));
    private final Door far = new Door(WITHER, Box.block(12, 64, 0));
    private final List<KeyStand> drops = List.of(new KeyStand(WITHER, feet), new KeyStand(BLOOD, feet));
    private final Options defaults = new Options(true, true, true, 48, "5B8CFF", "FFB347", "C38CFF");

    @Test
    void depthAndColours() {
        var shapes = new DoorGuide(List.of(red, coal), List.of(), drops, 2, false, feet, defaults, false).shapes();
        assertEquals(new Shape.Outline(red.box().grow(.02), 0x40ffb347, true, true), shapes.get(0));
        assertEquals(new Shape.Outline(red.box().grow(.02), 0xffffb347, false, true), shapes.get(1));
        assertEquals(new Shape.Label(new Vec3(1.5, 65.6, .5), "Blood · Need key", 0xffffb347, true, true),
                shapes.get(2));
        assertEquals(new Shape.Outline(coal.box().grow(.02), 0xff5b8cff, false, true), shapes.get(4));
        assertEquals("Open", assertInstanceOf(Shape.Label.class, shapes.get(5)).text());
        for (int i : List.of(6, 8)) {
            assertEquals(new Shape.Outline(Box.around(feet, .6, 1).grow(.1), 0xffc38cff, false, false),
                    shapes.get(i));
            var label = assertInstanceOf(Shape.Label.class, shapes.get(i + 1));
            assertFalse(label.throughWalls());
            assertEquals(i == 6 ? "Wither Key" : "Blood Key", label.text());
        }
    }

    @Test
    void lineSkipsWrongKindAndDistantDoors() {
        var line = new Options(false, false, true, 8, "abcdef", "", "");
        var guide = new DoorGuide(List.of(red, far, coal), List.of(), drops, 1, false, feet, line, false);
        assertEquals(List.of(new Shape.Line(feet.add(0, 1, 0), coal.box().center(), 0xffabcdef, true)),
                guide.shapes());
        assertTrue(new DoorGuide(List.of(red, far), List.of(), drops, 1, false, feet, line, false).shapes().isEmpty());
        assertTrue(new DoorGuide(List.of(coal), List.of(), drops, 0, false, feet, line, false).shapes().isEmpty());
        var both = new DoorGuide(List.of(far, coal, red), List.of(), drops, 2, true, feet, defaults, false);
        assertEquals(red.box().center(), assertInstanceOf(Shape.Line.class, both.shapes().getLast()).to());
    }

    @Test
    void noLineAndBadColours() {
        var options = new Options(true, true, false, 48, "+12345", "x", "zzzzzz");
        var shapes = new DoorGuide(List.of(red, coal), List.of(), drops, 0, true, feet, options, false).shapes()
                .stream().filter(Shape.Outline.class::isInstance).toList();
        assertEquals(6, shapes.size());
        assertEquals(0xff5b8cff, assertInstanceOf(Shape.Outline.class, shapes.get(1)).argb());
        assertEquals(0xffffb347, assertInstanceOf(Shape.Outline.class, shapes.get(3)).argb());
        assertEquals(0xffc38cff, assertInstanceOf(Shape.Outline.class, shapes.get(4)).argb());
    }

    @Test
    void stepPriority() {
        var doors = List.of(red, coal);
        var done = new DoorGuide(doors, List.of(), drops, 1, true, feet, defaults, true);
        assertTrue(done.shapes().isEmpty());
        assertEquals("done", done.step());
        assertEquals("open_blood_door", new DoorGuide(doors, List.of(), drops, 1, true, feet, defaults, false).step());
        assertEquals("open_wither_door", new DoorGuide(doors, List.of(), drops, 1, false, feet, defaults, false).step());
        assertEquals("pick_up_key", new DoorGuide(doors, List.of(), drops, 0, false, feet, defaults, false).step());
        assertEquals("find_key", new DoorGuide(doors, List.of(), List.of(), 0, false, feet, defaults, false).step());
        assertEquals("explore", new DoorGuide(List.of(red), List.of(), List.of(), 1, false, feet, defaults, false).step());
        assertEquals("explore", new DoorGuide(List.of(), List.of(), List.of(), 0, false, feet, defaults, false).step());
    }
}
