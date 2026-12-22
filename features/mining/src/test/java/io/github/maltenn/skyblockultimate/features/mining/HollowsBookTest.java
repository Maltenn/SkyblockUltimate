package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.HollowsBook.Evidence;
import java.util.List;
import org.junit.jupiter.api.Test;

class HollowsBookTest {
    private final HollowsBook book = new HollowsBook();
    private final Vec3 p = new Vec3(202, 31, 823);
    private final HollowsPlace place = HollowsPlace.CORLEONE;

    @Test
    void evidenceAndVersion() {
        for (var e : Evidence.values()) {
            assertTrue(book.learn("a", place, p, e, 0));
            assertEquals(e == Evidence.AREA_ENTRY || e == Evidence.MANUAL,
                    book.learn("a", place, p.add(8, 0, 0), e, 0));
            if (e == Evidence.NPC) assertTrue(book.learn("a", place, p.add(9, 0, 0), e, 0));
        }
        assertFalse(book.learn("a", place, p, Evidence.NPC, 0));
        long version = book.version();
        book.forget("a", place);
        assertEquals(version + 1, book.version());
        book.forget("a");
        assertEquals(version + 2, book.version());
    }

    @Test
    void boundsAndRetention() {
        for (Vec3 bad : List.of(p.add(-1, 0, 0), p.add(0, -1, 0), p.add(0, 0, 1), new Vec3(824, 188, 202),
                new Vec3(823, 189, 202), new Vec3(823, 188, 201)))
            assertFalse(book.learn("a", place, bad, Evidence.MANUAL, 0));
        for (int i = 0; i < 9; i++) book.learn("a" + i, place, p, Evidence.MANUAL, 0);
        assertTrue(book.spots("a0").isEmpty());
        book.arrive("a1", 520 * 60_000L);
        assertFalse(book.spots("a1").isEmpty());
        book.arrive("a1", 520 * 60_000L + 1);
        assertTrue(book.spots("a1").isEmpty());
    }
}
