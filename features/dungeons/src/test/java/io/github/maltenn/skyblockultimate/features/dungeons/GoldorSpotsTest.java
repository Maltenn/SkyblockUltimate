package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class GoldorSpotsTest {
    @Test
    void nearestAndExpiry() {
        var spots = new GoldorSpots();
        var feet = new Vec3(0, 0, 0);
        var all = EnumSet.of(TERMINAL, DEVICE, LEVER);
        spots.read(List.of(new NameTag(1, "Inactive Terminal", new Vec3(40, 0, 0)),
                new NameTag(2, "Inactive", new Vec3(41, 0, 0)),
                new NameTag(3, "Not Activated", new Vec3(-1, 0, 0)),
                new NameTag(4, "Inactive", new Vec3(41.1, 0, 0))), feet, 0);
        assertEquals(List.of(LEVER, TERMINAL, DEVICE), spots.nearest(all, 6).stream()
                .map(s -> s.mark().kind()).toList());
        var one = spots.nearest(EnumSet.of(TERMINAL, DEVICE), 1);
        assertEquals(1, one.size());
        assertEquals(TERMINAL, one.getFirst().mark().kind());
        spots.read(List.of(), feet, 29999);
        assertEquals(1, spots.nearest(all, 6).size());
        assertEquals(DEVICE, spots.nearest(all, 6).getFirst().mark().kind());
        spots.read(List.of(), feet, 30000);
        assertTrue(spots.nearest(all, 6).isEmpty());
    }
}
