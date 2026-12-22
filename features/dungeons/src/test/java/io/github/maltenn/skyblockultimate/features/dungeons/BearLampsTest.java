package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BearLamps.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import org.junit.jupiter.api.Test;

class BearLampsTest {
    private final BearLamps lamps = new BearLamps();

    private boolean change(double x, double y, double z, String from, String to) {
        return lamps.change(new BlockChanged(from, to, new Vec3(x, y, z), 0));
    }

    @Test void ringOnly() {
        assertFalse(change(33, 77, 5, COAL, LIGHT));
        assertTrue(change(33, 77, 11, COAL, LIGHT));
        assertTrue(change(34, 77, 11, COAL, LIGHT));
        assertFalse(change(34, 77, 12, COAL, LIGHT));
        assertFalse(change(7, 76, 34, COAL, LIGHT));
        assertFalse(change(7, 77, 34, "minecraft:air", LIGHT));
        assertFalse(change(7, 77, 34, COAL, "minecraft:air"));
        assertEquals(2, lamps.kills());
    }

    @Test void totalsAndMissedGreeting() {
        change(34, 77, 5, COAL, LIGHT);
        assertEquals(0, lamps.needed());
        lamps.floor("M4");
        assertEquals(30, lamps.needed());
        assertEquals("1+ kills", lamps.progress());
        change(7, 77, 34, COAL, LIGHT);
        change(7, 77, 34, LIGHT, COAL);
        assertEquals("1/30 kills", lamps.progress());
    }

    @Test void setAndLastLamp() {
        lamps.greeting();
        lamps.floor("F4");
        assertTrue(change(34, 77, 5, COAL, LIGHT));
        assertFalse(change(34, 77, 5, COAL, LIGHT));
        assertEquals("1/25 kills", lamps.progress());
        assertTrue(change(7, 77, 34, COAL, LIGHT));
        assertFalse(change(7, 77, 34, COAL, LIGHT));
        assertEquals(1, lamps.count());
        assertEquals("2+ kills", lamps.progress());
        assertTrue(change(34, 77, 5, LIGHT, COAL));
        assertTrue(lamps.called());
        assertTrue(change(7, 77, 34, LIGHT, COAL));
        assertFalse(lamps.called());
        assertEquals(0, lamps.kills());
    }
}
