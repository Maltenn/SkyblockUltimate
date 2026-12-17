package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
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
}
