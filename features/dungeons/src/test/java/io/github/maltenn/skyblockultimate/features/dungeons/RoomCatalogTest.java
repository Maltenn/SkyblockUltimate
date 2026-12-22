package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RoomCatalogTest {
    @Test void uniqueAndLicensed() {
        var rows = Set.copyOf(RoomCatalog.CORES.values()); // loader rejects duplicate hashes
        assertEquals(140, rows.size());
        assertEquals(140, rows.stream().map(RoomCatalog.Room::name).distinct().count());
        var types = Set.of("entrance", "normal", "rare", "puzzle", "trap", "miniboss", "fairy", "blood");
        for (var room : rows) {
            assertTrue(types.contains(room.type()));
            assertTrue(room.size() >= 1 && room.size() <= 4);
        }
        assertEquals("Altar", RoomCatalog.CORES.get(1591923028).name());
        assertFalse(RoomCatalog.CORES.containsKey(1140917779));
        assertNotNull(RoomCatalog.class.getResource("/data/dungeons/rooms.LICENSE.txt"));
    }
}
