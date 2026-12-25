package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CryptRoomsTest {
    private final CryptRooms rooms = new CryptRooms();

    @Test
    void countsDownWhereThePlayerStands() {
        assertFalse(rooms.needed(), "nothing read yet");
        rooms.opened(1);
        rooms.enter("Altar", Set.of(0, 1, 6), 3);
        assertEquals(3, rooms.here());
        rooms.opened(2);
        assertEquals(2, rooms.here());
        rooms.enter("Hallway", Set.of(2), 0);
        rooms.opened(3);
        assertEquals(0, rooms.here());
        rooms.enter("Altar", Set.of(0, 1, 6), 3);
        assertEquals(2, rooms.here(), "somebody else opened one elsewhere");
        rooms.opened(6);
        assertEquals(0, rooms.here());
        assertFalse(rooms.needed());
    }

    @Test
    void theNearestOtherRoom() {
        rooms.opened(0);
        rooms.enter("Far", Set.of(35), 2);
        rooms.enter("Near", Set.of(1, 2), 1);
        rooms.enter("Here", Set.of(0), 4);
        Vec3 feet = RoomGrid.centre(0, 70);
        assertEquals(Optional.of("Near"), rooms.next(feet));
        assertEquals(1, rooms.left("Near"));
        rooms.leave();
        assertEquals(Optional.of("Here"), rooms.next(feet));
    }

    @Test
    void aDisconnectBlamesNoRoom() {
        rooms.opened(1);
        rooms.enter("Altar", Set.of(0), 3);
        rooms.pause();
        rooms.enter("Altar", Set.of(0), 3);
        rooms.opened(4);
        assertEquals(3, rooms.here());
    }
}
