package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class MapLayoutTest {
    @Test void rechecksEntrance() {
        var a = new MapFixtures(0, 18).tile(32, GREEN).mark(32, "frame");
        var b = new MapFixtures().tile(18, GREEN).mark(18, "frame");
        assertEquals(a.layout, MapLayout.find(a.picture(1), "F7").orElseThrow());
        assertEquals(b.layout, MapLayout.find(b.picture(2), "F1").orElseThrow());
        var shifted = new MapFixtures(3, 16).tile(18, GREEN);
        assertEquals(shifted.layout, MapLayout.find(shifted.picture(3), "").orElseThrow());
    }

    @Test void floorOnlyIfNeeded() {
        var p = new MapFixtures().tile(0, 63).picture(1);
        assertEquals(new MapLayout(5, 16, 16), MapLayout.find(p, "M4").orElseThrow());
        assertEquals(new MapLayout(22, 11, 18), MapLayout.find(p, "F1").orElseThrow());
        assertTrue(MapLayout.find(p, "").isEmpty());
    }

    @Test void rejectsFrameInEmptyOrUnopenedTile() {
        var f = new MapFixtures().tile(0, GREEN).mark(1, "frame");
        assertTrue(MapLayout.find(f.picture(1), "F7").isEmpty());
        assertTrue(MapLayout.find(f.tile(1, 85).picture(2), "F7").isEmpty());
        f.markers.clear();
        f.markers.add(new MapMarker("frame", 21, 10, 0, Optional.empty()));
        assertTrue(MapLayout.find(f.picture(3), "F7").isEmpty());
    }
}
