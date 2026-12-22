package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TunnelsFootprint.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TunnelsFootprintTest {
    @Test void coordinatesAndChanges() {
        assertEquals(-1, cell(-.01));
        assertEquals(-1, cell(-1));
        assertEquals(-1, cell(-6));
        assertEquals(-2, cell(-7));
        assertEquals(1, cell(6));
        for (Area a : new Area[] {Area.CAMP, Area.CENTER}) {
            var map = new TunnelsFootprint();
            map.mark(-1, -2, a, 90);
            long version = map.version();
            map.mark(-1, -2, a, 90);
            map.mark(-1, -2, Area.TUNNELS, 90);
            assertEquals(version, map.version());
            map.mark(-1, -2, Area.TUNNELS, 110);
            assertEquals(new Cell(-1, -2, a, 90, 110), map.get(0));
            map.mark(-1, -2, Area.TUNNELS, 80);
            assertEquals(new Cell(-1, -2, Area.TUNNELS, 80, 110), map.get(0));
            assertEquals(1, map.size());
            assertEquals(map.save(), load(map.save()).save());
        }
    }

    @Test void skipsBadEntries() {
        assertEquals(0, load("v2;0,0,0,1,1").size());
        assertEquals("v1;0,0,1,-1,a", load("v1;bad;0,0,9,0,0;0,0,0,9,1;rt,0,0,0,0;0,-rt,0,0,0;"
                + "*,0,0,0,0;0,0,1,-1,a").save());
    }

    @Test void countCap() {
        var map = new TunnelsFootprint();
        for (int i = 0; i <= LIMIT; i++) map.mark(i % 100, i / 100, Area.LAKE, 100);
        assertTrue(map.full());
        assertEquals(LIMIT, map.size());
        assertEquals(map.save(), load(map.save()).save());
    }

    @Test void byteCapAndPastedOverflowKeepCompleteOldestEntries() {
        var map = new TunnelsFootprint();
        var text = new StringBuilder("v1;");
        for (int i = 0; i < LIMIT; i++) {
            int x = i % 100, z = i / 100;
            map.mark(x, z, Area.CENTER, Integer.MIN_VALUE);
            text.append(new Cell(x, z, Area.CENTER, Integer.MIN_VALUE, Integer.MIN_VALUE).encode()).append(';');
        }
        assertTrue(map.full());
        assertTrue(map.size() < LIMIT);
        String saved = map.save();
        assertTrue(saved.getBytes(StandardCharsets.UTF_8).length <= BYTES);
        var loaded = load(text.toString());
        assertTrue(loaded.full());
        assertEquals(saved, loaded.save());
        assertEquals(saved, load(saved).save());
        assertEquals(0, loaded.get(0).x());
    }

    @Test void wideningCannotOverflow() {
        var map = new TunnelsFootprint();
        for (int i = 0; i < 3900; i++) map.mark(-900 + i % 100, -900 + i / 100, Area.TUNNELS, 0);
        for (int i = 0; i < 3900 && !map.full(); i++) map.mark(-900 + i % 100, -900 + i / 100, Area.TUNNELS, Integer.MIN_VALUE);
        assertTrue(map.full());
        assertTrue(map.save().length() <= BYTES);
        assertEquals(map.save(), load(map.save()).save());
    }
}
