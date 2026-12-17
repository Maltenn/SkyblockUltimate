package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class RareCreaturesEndsTest {
    private static final Species WALKER = SeaCreatureCatalog.byKey("sea_walker").orElseThrow();
    private static final Instant START = Instant.EPOCH;
    private final RareCreatures tracks = new RareCreatures();

    RareCreaturesEndsTest() {
        tracks.configure("common", 6);
        tracks.caught(WALKER, 1, START);
    }

    private static Mob body(int id, String name, int hp) {
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.of(100),
                false, Optional.empty(), false, List.of(), new Vec3(id, 64, 0), Optional.empty());
    }

    private static Mob walker(int hp) {
        return body(1, WALKER.name(), hp);
    }

    private void read(int seconds, Mob... mobs) {
        tracks.snapshot(List.of(mobs), Optional.of(new Vec3(0, 64, 0)), START.plusSeconds(seconds));
    }

    @Test
    void originalStreamWithoutTiming() {
        read(0, walker(100));
        read(2, walker(0));
        assertEquals(List.of(new RareCreatures.Seen(WALKER, true),
                new RareCreatures.Gone(WALKER, true, "killed", 2)), tracks.drain());
        assertTrue(tracks.drainEnded().isEmpty());
    }

    @Test
    void fullThenDamagedEndsOnce() {
        tracks.keepEnds();
        read(0, walker(100));
        read(2, walker(80));
        read(3, walker(40));
        read(4, walker(0));
        tracks.died(1, START.plusSeconds(5));
        assertEquals(List.of(new RareCreatures.Ended(WALKER, true, "killed", START,
                Optional.of(START.plusSeconds(2)), Optional.of(START), START.plusSeconds(4),
                true, OptionalLong.of(100))), tracks.drainEnded());
        assertTrue(tracks.drainEnded().isEmpty());
    }

    @Test
    void onlyCurrentIdCanConfirmDeathWhileMissing() {
        tracks.keepEnds();
        read(0, walker(40));
        read(1);
        tracks.died(2, START.plusSeconds(400));
        assertTrue(tracks.drainEnded().isEmpty());
        assertFalse(tracks.fights(START).getFirst().visible());
        tracks.died(1, START.plusSeconds(2));
        var end = tracks.drainEnded().getFirst();
        assertEquals("killed", end.reason());
        assertEquals(START.plusSeconds(2), end.end());
        assertFalse(end.fresh());
    }

    @Test
    void hydraKeepsOneClockAcrossBodies() {
        tracks.keepEnds();
        read(0, body(1, "Water Hydra", 100));
        read(1, body(2, "Water Hydra", 50));
        tracks.died(1, START.plusSeconds(1));
        read(2, body(2, "Water Hydra", 0));
        var ends = tracks.drainEnded();
        assertEquals(1, ends.size());
        assertTrue(ends.getFirst().fresh());
        assertEquals(START, ends.getFirst().first());
        assertEquals(Optional.of(START.plusSeconds(1)), ends.getFirst().firstHit());
    }

    @Test
    void latestDamageWinsWithoutRestartingClock() {
        tracks.caught(WALKER, 1, START);
        read(0, walker(100), body(2, WALKER.name(), 80));
        read(1, walker(90), body(2, WALKER.name(), 80));
        assertEquals(1, tracks.fights(START).getFirst().mobId());
        read(2, walker(90), body(2, WALKER.name(), 60));
        Fight target = tracks.fights(START.plusSeconds(2)).getFirst();
        assertEquals(2, target.mobId());
        assertEquals(Optional.of(START), target.firstHit());
    }
}
