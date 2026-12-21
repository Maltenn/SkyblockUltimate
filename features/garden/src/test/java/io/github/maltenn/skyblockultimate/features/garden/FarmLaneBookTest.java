package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmLaneBook.Axis.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.FarmLaneBook.End;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FarmLaneBookTest {
    private final FarmLaneBook book = new FarmLaneBook();
    private long time;

    private FarmLaneBook.Farm east(int z, int end) {
        return book.record("wheat", new End(X, 1, new Vec3(0, 70, z), new Vec3(end, 70, z), ++time)).farm();
    }

    @Test
    void areasAndMargins() {
        var first = east(80, 60);
        var second = east(110, 100);
        Vec3 p = new Vec3(68, 70, 84);
        assertSame(first, book.match("wheat", X, p));
        assertNull(book.match("wheat", X, p.add(1, 0, 0)));
        assertNull(book.match("wheat", X, p.add(0, 0, 1)));
        assertNull(book.match("wheat", X, p.add(0, 10, 0)));
        assertNull(book.match("melon", X, p));
        assertNull(book.match("wheat", Z, p));
        assertSame(second, book.match("wheat", X, p.add(0, 0, 26)));
    }

    @Test
    void medianSurvivesReloadAndExtension() {
        var farm = east(80, 60);
        for (int i = 0; i < 4; i++) east(80, 60);
        east(80, 28);
        assertEquals(60, farm.end(1));
        east(80, 85);
        east(80, 85);
        assertEquals(60, farm.end(1));
        east(80, 85);
        assertEquals(85, farm.end(1));
        var west = new End(X, -1, new Vec3(85, 70, 82), new Vec3(5, 68, 82), ++time);
        assertTrue(book.record("wheat", west).learned());
        assertFalse(book.record("wheat", west).learned());
        var saved = book.encode();
        var copy = FarmLaneBook.decode(k -> Optional.ofNullable(saved.get(k)));
        assertEquals(saved, copy.encode());
        assertEquals(80L, copy.match("wheat", X, west.feet()).length());
    }

    @Test
    void evictionAndDamage() {
        for (int z = 80; z <= 110; z += 10) east(z, 60);
        east(80, 61);
        east(120, 62);
        assertEquals(4, book.encode().size());
        assertNull(book.match("wheat", X, new Vec3(0, 70, 90)));
        assertNotNull(book.match("wheat", X, new Vec3(0, 70, 80)));
        for (String bad : new String[]{"", "garbage", "X 1 NaN", "Z 1 2 3 4 5 0 6", "X 1 1 1 2 2 0 0"}) {
            assertTrue(FarmLaneBook.decode(k -> Optional.of(bad)).encode().isEmpty());
        }
    }
}
