package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MirrorRoomTest {
    @Test void names() {
        assertEquals("Lava Maze", MirrorRoom.of("LAVA_MAZE").orElseThrow().label());
        assertEquals("Upside Down", MirrorRoom.of("upside_down").orElseThrow().label());
        assertEquals("Tubulator", MirrorRoom.of("tubulator").orElseThrow().label());
        for (var room : MirrorRoom.values()) assertEquals(room, MirrorRoom.of(room.id()).orElseThrow());
        assertTrue(MirrorRoom.of("turbulator").isEmpty());
    }
}
