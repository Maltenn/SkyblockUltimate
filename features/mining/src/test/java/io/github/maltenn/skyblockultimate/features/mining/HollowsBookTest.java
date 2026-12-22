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

    @Test void explorationFollowsLobbyLifetimeWithoutRepublishingPlaces() {
        book.arrive("a", 0);
        long before = book.version();
        book.explored("a").mark(8);
        book.explored("a").mark(8);
        assertEquals(before, book.version());
        assertEquals(1, book.exploredVersion());
        book.arrive("b", 1);
        assertEquals(0, book.explored("b").count());
        book.arrive("a", 520 * 60_000L);
        assertTrue(book.explored("a").snapshot().get(8));
        book.arrive("a", 520 * 60_000L + 1);
        assertEquals(0, book.explored("a").count());
        book.explored("a").mark(9);
        book.forget("a");
        assertEquals(0, book.explored("a").count());
    }

    @Test void blankCannotSaveOrEvictExploration() {
        for (int i = 0; i < 8; i++) book.arrive("s" + i, i);
        book.explored("s0").mark(1);
        book.arrive("", 9);
        book.explored("").mark(1);
        assertEquals(0, book.explored("").count());
        assertEquals(1, book.explored("s0").count());
        book.arrive("s8", 10);
        assertEquals(0, book.explored("s0").count());
    }
}
