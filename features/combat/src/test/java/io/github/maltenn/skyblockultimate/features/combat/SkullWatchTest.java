package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class SkullWatchTest {
    private final SkullWatch watch = new SkullWatch();

    private HeadStand head(int id, long age, int x, String item) {
        return new HeadStand(id, Optional.ofNullable(item), "skin" + id,
                GlyphTrackerTest.HERE.add(x, 0, 0), OptionalLong.of(age));
    }

    private SkullWatch.Snapshot read(boolean guess, String extra, HeadStand... heads) {
        return watch.update(List.of(heads), GlyphTrackerTest.BOSS, Optional.of(GlyphTrackerTest.HERE),
                extra.isEmpty() ? Set.of() : Set.of("skin1"), extra, guess);
    }

    @Test
    void explicitSkinsDisableGuessingAndRespectDistance() {
        var result = read(true, "skin3, skin2", head(1, 99, 18, null), head(2, 100, 4, null),
                head(3, 1, 21, null), head(4, 1, 1, null));
        assertEquals(2, result.skulls().size());
        assertEquals(2, result.skulls().getFirst().id());
    }

    @Test
    void guessesUseFirstObservationAndEdgesFireOnce() {
        var young = head(1, 59, 2, null);
        assertFalse(read(false, "", young).spawned());
        var first = read(true, "", young, head(2, 60, 2, null), head(3, 1, 1, "ITEM"), head(4, 1, 9, null));
        assertEquals(1, first.skulls().size());
        assertTrue(first.spawned());
        var later = read(true, "", head(1, 90, 10, null), head(4, 3, 1, null));
        assertFalse(later.spawned());
        assertEquals(1, later.skulls().size());
        assertTrue(read(true, "").cleared());
        assertFalse(read(true, "").cleared());
    }

    private static final String NUKEKUBI = "eb07594e2df273921a77c101d0bfdfa1115abed5b9b2029eb496ceba9bdbb4b3";
    private static final String SOS = "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b";

    private static HeadStand skin(int id, String texture, int x, long age) {
        return new HeadStand(id, Optional.empty(), texture, GlyphTrackerTest.HERE.add(x, 0, 0), OptionalLong.of(age));
    }

    private static List<Integer> ids(SkullWatch watch, List<Vec3> rivals, HeadStand... heads) {
        return watch.update(List.of(heads), GlyphTrackerTest.BOSS, Optional.of(GlyphTrackerTest.HERE), rivals,
                HeadSkins.NUKEKUBI, "", true).skulls().stream().map(SkullWatch.Skull::id).toList();
    }

    @Test
    void guessesOnlyUntilTheFirstKnownSkin() {
        var seen = new AtomicBoolean();
        var fight = new SkullWatch(seen);
        assertEquals(List.of(1), ids(fight, List.of(), skin(1, "other", 2, 3), skin(2, SOS, 3, 3)));
        assertEquals(List.of(3), ids(fight, List.of(), skin(1, "other", 2, 7), skin(3, NUKEKUBI, 4, 900)));
        assertEquals(List.of(), ids(fight, List.of(), skin(1, "other", 2, 11)));
        // The next fight and the next island know it too.
        assertEquals(List.of(), ids(new SkullWatch(seen), List.of(), skin(4, "other", 2, 3)));
    }

    @Test
    void headsBesideAnotherPlayersBossAreNotOurs() {
        Vec3 boss = GlyphTrackerTest.BOSS.orElseThrow().position();
        var far = skin(1, NUKEKUBI, 15, 3);
        double x = far.position().x();
        assertTrue(far.position().distanceTo(boss) > 8);
        assertEquals(List.of(1), ids(new SkullWatch(), List.of(), far));
        assertEquals(List.of(1), ids(new SkullWatch(), List.of(new Vec3(x + 40, boss.y(), boss.z())), far));
        assertEquals(List.of(), ids(new SkullWatch(), List.of(new Vec3(x + 1, boss.y(), boss.z())), far));
        // Beside our own boss it is ours, however close the other one stands.
        var near = skin(2, NUKEKUBI, 3, 3);
        assertEquals(List.of(2), ids(new SkullWatch(), List.of(near.position()), near));
    }
}
