package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoomGridTest {
    @Test void boundaries() {
        for (int i = 0; i < 36; i++) {
            var p = RoomGrid.centre(i, 70);
            assertEquals(i, RoomGrid.cell(p));
            assertEquals(i, RoomGrid.cell(p.add(-15, 0, -15)));
            assertEquals(i, RoomGrid.cell(p.add(15.99, 0, 15.99)));
            assertEquals(-1, RoomGrid.cell(p.add(16, 0, 0)));
            assertEquals(-1, RoomGrid.cell(p.add(0, 0, -15.01)));
            assertTrue(RoomGrid.inside(p, 71));
            assertFalse(RoomGrid.inside(p, 70));
        }
        assertEquals(-1, RoomGrid.cell(new Vec3(-201, 60, -185)));
        assertEquals(-1, RoomGrid.cell(new Vec3(-185, 60, -8)));
        assertEquals(List.of(1, 6), RoomGrid.neighbours(0));
        assertEquals(List.of(29, 34), RoomGrid.neighbours(35));
    }
}
