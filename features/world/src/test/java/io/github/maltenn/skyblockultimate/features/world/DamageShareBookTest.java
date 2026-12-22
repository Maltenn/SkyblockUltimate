package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Encounter;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import java.util.*;
import org.junit.jupiter.api.Test;

class DamageShareBookTest {
    private final DamageShareBook book = new DamageShareBook();
    private final Vec3 here = new Vec3(0, 64, 0);
    private final Encounter rare = rare(1, 0, 0);
    private final NameTag splash = tag(10, 60, 0);

    private Encounter rare(int id, double x, long at) {
        return new Encounter(id, RareKind.SPHINX, Owner.OTHER, at, at, here.add(x, 0, 0),
                OptionalLong.of(9000), OptionalLong.of(10000), null);
    }

    private NameTag tag(int id, int amount, double x) {
        return new NameTag(id, String.valueOf(amount), here.add(x, 0, 0));
    }

    private void hit() {
        book.attacked(1, here, 0, List.of(rare), List.of(), List.of());
    }

    private List<Encounter> read(long now, NameTag... tags) {
        return book.read(List.of(rare), List.of(), List.of(tags), now, 1);
    }

    @Test
    void onlyFreshTagsCountOnce() {
        read(0, splash);
        assertNull(book.estimate(rare, 1));
        book.attacked(1, here, 1, List.of(rare), List.of(), List.of(splash));
        read(100, splash, tag(11, 80, 5.01));
        assertNull(book.estimate(rare, 1));
        read(200, splash, tag(11, 80, 0), tag(12, 50, 5));
        assertEquals(50, book.estimate(rare, 1).damage());
        assertFalse(book.estimate(rare, 1).contested());
    }

    @Test
    void twoHitsAndRepeatedId() {
        hit();
        hit();
        read(200, splash);
        read(400, splash);
        assertEquals(60, book.estimate(rare, 1).damage());
        assertEquals(List.of(rare), read(600, splash, tag(11, 40, 0)));
        assertEquals(100, book.estimate(rare, 1).progress());
        hit();
        assertTrue(read(800, tag(12, 30000, 0)).isEmpty());
        assertEquals(10000, book.estimate(rare, 1).damage());
    }

    @Test
    void crowdedReadUsesSmallestAmounts() {
        hit();
        read(200, splash, tag(11, 500, 0), tag(12, 20, 0));
        assertEquals(20, book.estimate(rare, 1).damage());
        assertTrue(book.estimate(rare, 1).contested());
        hit();
        hit();
        read(400, tag(13, 11, 0), tag(14, 23, 0));
        assertEquals(54, book.estimate(rare, 1).damage());
    }

    @Test
    void allowsOneReadBeyondAttackWindow() {
        for (long delay : List.of(900L, 1100L, 1101L)) {
            book.clear();
            hit();
            read(delay, splash);
            assertEquals(delay <= 1100, book.estimate(rare, 1) != null);
        }
    }

    @Test
    void firstHitCanPrecedeBody() {
        book.attacked(1, here, 0, List.of(), List.of(), List.of());
        read(1000, splash);
        assertEquals(60, book.estimate(rare, 1).damage());
        book.clear();
        book.attacked(1, here, 0, List.of(), List.of(), List.of());
        read(1001, splash);
        assertNull(book.estimate(rare, 1));
    }

    @Test
    void knownNeighbourIsExcludedButStandCanMatchHorizontally() {
        var other = new Mob(2, "Zombie", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), here, Optional.empty());
        book.attacked(2, here, 0, List.of(rare), List.of(other), List.of());
        read(100, splash);
        assertNull(book.estimate(rare, 1));
        book.attacked(3, here.add(1.5, 8, 0), 100, List.of(rare), List.of(), List.of(splash));
        read(200, tag(11, 80, 0));
        assertEquals(80, book.estimate(rare, 1).damage());
    }

    @Test
    void missingHealthAndMax() {
        var phase = new Encounter(1, RareKind.KING, Owner.OTHER, 0, 0, here,
                OptionalLong.empty(), OptionalLong.empty(), null);
        hit();
        book.read(List.of(phase), List.of(), List.of(splash), 100, 1);
        assertNull(book.estimate(phase, 1));
        var unknown = new Encounter(1, RareKind.KING, Owner.OTHER, 0, 200, here,
                OptionalLong.of(2000), OptionalLong.empty(), null);
        book.read(List.of(unknown), List.of(), List.of(splash, tag(11, 1000, 0)), 200, 1);
        var total = book.estimate(unknown, 1);
        assertEquals(1000, total.damage());
        assertNull(total.progress());
        assertFalse(total.secured());
        assertEquals(-1, total.percent());
    }

    @Test
    void replacementKeepsLatchOnlyWithinBothLimits() {
        for (var next : List.of(rare(2, 8, 3000), rare(2, 8.1, 3000), rare(2, 8, 3001))) {
            book.clear();
            hit();
            read(0, tag(10, 101, 0));
            book.read(List.of(rare, next), List.of(), List.of(), next.lastSeen(), 1);
            if (next.lastSeen() == 3000 && next.lastPosition().x() == 8) {
                assertTrue(book.estimate(next, 1).secured());
                assertNull(book.estimate(rare, 1));
            } else assertNull(book.estimate(next, 1));
        }
    }

    @Test
    void killedAndLateOwnerDiscardDamage() {
        hit();
        read(0, splash);
        book.remove(1);
        var next = rare(2, 0, 100);
        book.read(List.of(next), List.of(), List.of(), 100, 1);
        assertNull(book.estimate(next, 1));
        hit();
        read(0, splash);
        book.read(List.of(rare.with(Owner.OWN, null)), List.of(), List.of(), 0, 1);
        assertNull(book.estimate(rare, 1));
    }

    @Test
    void nearbyFightsSplitByNearestAndRejectAmbiguousStand() {
        var other = rare(2, 2, 0);
        var both = List.of(rare, other);
        book.attacked(3, here.add(1, 0, 0), 0, both, List.of(), List.of());
        book.read(both, List.of(), List.of(splash), 100, 1);
        assertNull(book.estimate(rare, 1));
        assertNull(book.estimate(other, 1));
        hit();
        book.attacked(2, other.lastPosition(), 0, both, List.of(), List.of());
        book.read(both, List.of(), List.of(tag(11, 22, 1.8), tag(12, 33, .1)), 200, 1);
        assertEquals(33, book.estimate(rare, 1).damage());
        assertEquals(22, book.estimate(other, 1).damage());
    }
}
