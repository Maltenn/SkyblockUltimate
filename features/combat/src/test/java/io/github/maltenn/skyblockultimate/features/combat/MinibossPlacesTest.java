package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AreaMiniboss.GOLDEN_GHOUL;
import static io.github.maltenn.skyblockultimate.features.combat.AreaMiniboss.OLD_WOLF;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class MinibossPlacesTest {
    private static final Vec3 ME = new Vec3(0, 64, 0);
    private final MinibossPlaces places = new MinibossPlaces("");

    private static MinibossPlaces.Seen ghoul(int id, double x) {
        return new MinibossPlaces.Seen(id, GOLDEN_GHOUL, new Vec3(x, 64, 0));
    }

    private void read(long now, MinibossPlaces.Seen... seen) {
        places.read(List.of(seen), ME, now);
    }

    /** One dies and the next stands there after {@code took}. */
    private long cycle(int id, long now, long took) {
        read(now, ghoul(id, 5));
        places.died(id, now + 1000);
        read(now + 1000);
        read(now + 1000 + took, ghoul(id + 1, 6));
        return now + 1000 + took;
    }

    @Test
    void eachPlaceHasItsOwnClock() {
        read(0, ghoul(1, 5), ghoul(2, 30));
        assertTrue(places.due(ME, 0).isEmpty());
        places.died(1, 1000);
        read(1000, ghoul(2, 30));
        places.died(2, 4000);
        read(4000);
        var due = places.due(ME, 5000);
        assertEquals(List.of(3000L, 6000L), due.stream().map(MinibossPlaces.Due::left).toList());
        assertEquals(5, due.getFirst().place().x());
        assertFalse(due.getFirst().learned());
        assertEquals(0, places.due(ME, 9000).getFirst().left());
        // The next one stands at the first place: only the other is still open.
        read(9000, ghoul(3, 6));
        assertEquals(List.of(30.0), places.due(ME, 9000).stream().map(d -> d.place().x()).toList());
    }

    @Test
    void aMobDiesFarFromHomeAndItsHomeIsTimed() {
        read(0, ghoul(1, 5));
        read(500, ghoul(1, 25));
        places.died(1, 1000);
        read(1000);
        assertEquals(5, places.due(ME, 1000).getFirst().place().x());
    }

    @Test
    void timesAreLearnedAfterThreeWatchedReturns() {
        long now = cycle(1, 0, 5000);
        now = cycle(2, now, 4000);
        assertEquals(7000, places.usual(GOLDEN_GHOUL));
        now = cycle(3, now, 9000);
        assertEquals(5000, places.usual(GOLDEN_GHOUL));
        assertEquals(7000, places.usual(OLD_WOLF));
        places.died(4, now);
        read(now);
        assertTrue(places.due(ME, now).getFirst().learned());
        var again = new MinibossPlaces(places.save());
        assertEquals(5000, again.usual(GOLDEN_GHOUL));
        assertEquals(places.save(), again.save());
    }

    @Test
    void aReturnNobodyWatchedTeachesNothing() {
        read(0, ghoul(1, 5));
        places.died(1, 1000);
        read(1000);
        places.read(List.of(), new Vec3(60, 64, 0), 2000);
        read(4000, ghoul(2, 5));
        assertFalse(places.save().contains("~"));
        places.died(2, 5000);
        read(5000);
        places.lookedAway();
        read(9000, ghoul(3, 5));
        assertFalse(places.save().contains("~"));
        assertTrue(places.due(ME, 9000).isEmpty());
    }

    @Test
    void aPlaceCountsAfterTwoAndAStraySpotIsForgotten() {
        read(0, ghoul(1, 5));
        assertEquals("", places.save());
        places.died(1, 1000);
        read(1000);
        read(30_000);
        assertTrue(places.due(ME, 30_000).isEmpty());
        read(31_000, ghoul(2, 5));
        assertEquals("", places.save());
        // Walking off and back shows the same one again.
        places.lookedAway();
        read(32_000, ghoul(2, 9));
        assertEquals("", places.save());
        read(33_000, ghoul(2, 9), ghoul(3, 7));
        assertEquals("golden_ghoul@6,64,0", places.save());
    }

    @Test
    void farPlacesStaySilentAndDamagedSavesAreIgnored() {
        var saved = new MinibossPlaces("golden_ghoul@100,64,0;nobody@1,2,3;golden_ghoul@x;old_wolf~99999,5000;;golden_ghoul~1");
        assertEquals("golden_ghoul@100,64,0;old_wolf~5000", saved.save());
        saved.read(List.of(ghoul(1, 100)), ME, 0);
        saved.died(1, 0);
        saved.read(List.of(), ME, 0);
        assertTrue(saved.due(ME, 0).isEmpty());
        assertEquals(1, saved.due(new Vec3(60, 64, 0), 0).size());
    }
}
