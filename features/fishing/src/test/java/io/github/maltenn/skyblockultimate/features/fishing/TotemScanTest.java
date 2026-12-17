package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class TotemScanTest {
    private static final Vec3 PLAYER = new Vec3(0, 64, 0);
    private static final String NAME = "Totem of Corruption";

    private NameTag tag(int id, String text, double x, double y) {
        return new NameTag(id, text, PLAYER.add(x, y, 0));
    }

    @Test
    void nearestStackWinsInEitherOrder() {
        var seen = TotemScan.DEFAULT.read(List.of(tag(1, NAME, 0, 2), tag(4, NAME, .5, 2),
                tag(5, "Owner: Alex", .5, 1), tag(2, "Owner: Me", 0, 1),
                tag(3, "1m 12s", 0, 3), tag(6, "33s", .5, 3)), PLAYER);
        assertEquals(2, seen.size());
        assertEquals("Me", seen.getFirst().owner());
        assertEquals(72, seen.getFirst().seconds().orElseThrow());
        assertEquals(65, seen.getFirst().bottom());
        assertEquals(67, seen.getFirst().top());
        assertEquals("Alex", seen.getLast().owner());
        assertEquals(33, seen.getLast().seconds().orElseThrow());
    }

    @Test
    void partialAndInvalidStacks() {
        var seen = TotemScan.DEFAULT.read(List.of(tag(1, NAME, 0, 0), tag(2, "Owner: Me", .6, 3),
                tag(3, "19s", 0, 3.1), tag(4, "9".repeat(50) + "m 5s", 0, 1),
                tag(5, NAME, 5, 0), tag(6, "8s", 5, 1), tag(7, "Owner: Sam", 5.7, 1)), PLAYER);
        assertEquals("Me", seen.getFirst().owner());
        assertTrue(seen.getFirst().seconds().isEmpty());
        assertEquals("", seen.getLast().owner());
        assertEquals(8, seen.getLast().seconds().orElseThrow());
    }
}
