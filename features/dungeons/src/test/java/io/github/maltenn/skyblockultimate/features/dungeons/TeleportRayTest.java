package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TeleportRayTest {
    @Test
    void forwardOnlyInProjectionOrder() {
        var south = new Pad(0, 0, 4);
        var far = new Pad(0, 0, 8);
        var west = new Pad(-4, 0, 0);
        var east = new Pad(4, 0, 0);
        var north = new Pad(0, 0, -4);
        var diagonal = new Pad(-4, 0, 4);
        var layout = TeleportPads.read(Set.of(far, south, west, east, north, diagonal,
                new Pad(1, 0, 5), new Pad(0, 0, 1)));
        var from = new Pad(0, 0, 0).top();
        assertEquals(List.of(south, far), TeleportRay.along(layout, from, new Look(0, 90), Set.of()));
        assertEquals(List.of(far), TeleportRay.along(layout, from, new Look(0, 0), Set.of(south)));
        assertEquals(List.of(north), TeleportRay.along(layout, from, new Look(180, 0), Set.of()));
        assertEquals(List.of(west), TeleportRay.along(layout, from, new Look(90, 0), Set.of()));
        assertEquals(List.of(east), TeleportRay.along(layout, from, new Look(-90, 0), Set.of()));
        assertEquals(List.of(diagonal), TeleportRay.along(layout, from, new Look(45, 0), Set.of()));
    }
}
