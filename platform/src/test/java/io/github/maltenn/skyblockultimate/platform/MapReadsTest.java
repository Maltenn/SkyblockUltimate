package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MapReadsTest {
    @Test void coordinatesAndSlot() {
        assertEquals(0, MapReads.pixel((byte) -128));
        assertEquals(64, MapReads.pixel((byte) 0));
        assertEquals(127.5, MapReads.pixel((byte) 127));
        assertEquals(15, MapReads.rotation(16));
        assertEquals(0, MapReads.rotation(-1));
        assertTrue(MapReads.readable(8, true, true));
        assertFalse(MapReads.readable(7, true, true));
        assertFalse(MapReads.readable(8, true, false));
        assertFalse(MapReads.readable(8, false, true));
    }

    @Test void theMapStaysBehindTheArrowsOfABow() {
        assertEquals(1024, MapReads.held(1024, null, false));
        assertEquals(1024, MapReads.held(null, 1024, false));
        assertEquals(7, MapReads.held(7, 1024, false));
        assertNull(MapReads.held(null, 1024, true));
        assertNull(MapReads.held(null, null, false));
    }

    @Test void snapshots() {
        var reads = new MapReads();
        var pixels = new byte[16384];
        var marks = List.of(new MapMarker("frame", 1, 2, 3, Optional.empty()));
        var first = reads.update(5, pixels, marks);
        assertSame(first, reads.update(5, pixels.clone(), marks));
        pixels[1] = -1;
        assertEquals(0, first.color(1, 0));
        var next = reads.update(5, pixels, marks);
        next.colors()[1] = 0;
        assertEquals(255, next.color(1, 0));
        assertEquals(first.version() + 1, next.version());
        assertEquals(next.version() + 1, reads.update(5, pixels,
                List.of(new MapMarker("frame", 2, 2, 3, Optional.empty()))).version());
    }
}
