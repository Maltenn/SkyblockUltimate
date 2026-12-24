package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class RareCreaturesTest {
    private static final Instant START = Instant.EPOCH;
    private static final Species JAWBUS = SeaCreatureCatalog.byKey("lord_jawbus").orElseThrow();
    private static final Optional<Vec3> SELF = Optional.of(new Vec3(0, 64, 0));
    private final RareCreatures tracker = new RareCreatures();

    private static Mob mob(int id, String name, double x, long hp) {
        Vec3 position = new Vec3(x, 64, 0);
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.of(hp), OptionalLong.of(100),
                false, Optional.empty(), false, List.of(), position, Optional.of(Box.around(position, 1, 2)));
    }

    private static Mob jaw(int id, double x) {
        return mob(id, JAWBUS.name(), x, 100);
    }

    private List<RareCreature> read(long ms, Mob... mobs) {
        Instant now = START.plusMillis(ms);
        tracker.snapshot(List.of(mobs), SELF, now);
        return tracker.alive(now);
    }

    @Test
    void repeatedNamesStillFollowSettingsPositionsAndWorldReset() {
        assertTrue(read(0, mob(1, "Taurus", 2, 100)).isEmpty());
        tracker.configure("epic", 6);
        assertEquals(4.0, read(100, mob(1, "Taurus", 4, 100)).getFirst().distance());
        tracker.clear();
        tracker.configure("legendary", 6);
        assertTrue(read(200, mob(1, "Taurus", 4, 100)).isEmpty());
        assertEquals(7.0, read(300, jaw(1, 7)).getFirst().distance());
        assertEquals(8.0, read(400, jaw(1, 8)).getFirst().distance());
    }

    @Test
    void exactCatalogNamesAndSlayerExclusions() {
        Mob boss = new Mob(4, "Thunder", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                true, Optional.empty(), false, List.of(), SELF.orElseThrow(), Optional.empty());
        Mob owned = new Mob(5, "Thunder", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.of("Player"), false, List.of(), SELF.orElseThrow(), Optional.empty());
        Mob epic = mob(3, "Taurus", 3, 90);
        var alive = read(0, mob(1, "Baby Magma Slug", 1, 100), mob(2, "Thunderbolt", 2, 100),
                epic, boss, owned, mob(6, "  thUNDER ", 4, 75));
        assertEquals(List.of("Thunder"), alive.stream().map(c -> c.species().name()).toList());
        tracker.configure("epic", 6);
        assertEquals("Taurus", read(200, epic).getFirst().species().name());
        tracker.configure("mythic", 6);
        assertEquals(2, read(400, epic, mob(7, "Yeti", 5, 100)).size());
    }

    @Test
    void claimsAreLimitedByDistanceTimeAndFirstSight() {
        tracker.caught(JAWBUS, 2, START);
        var alive = read(500, jaw(1, 12), jaw(2, 20));
        assertTrue(alive.getFirst().own());
        assertFalse(alive.getLast().own());
        assertEquals(List.of(new RareCreatures.Seen(JAWBUS, true)), tracker.drain());
        alive = read(2000, jaw(1, 12), jaw(2, 1), jaw(3, 2));
        assertEquals(1, alive.stream().filter(RareCreature::own).count());
        assertEquals(List.of(new RareCreatures.Seen(JAWBUS, false)), tracker.drain());
        tracker.caught(JAWBUS, 1, START.plusSeconds(3));
        read(3500, jaw(1, 12), jaw(2, 1), jaw(3, 2));
        assertEquals(List.of(new RareCreatures.Seen(JAWBUS, false)), tracker.drain());
    }

    @Test
    void doubleHookReservesExistingIdsAndCapPrioritizesOwn() {
        read(0, jaw(1, 1));
        tracker.caught(JAWBUS, 2, START);
        var alive = read(500, jaw(4, 8), jaw(3, 4), jaw(2, 2), jaw(1, 1));
        assertEquals(List.of(true, true, false, false), alive.stream().map(RareCreature::own).toList());
        assertEquals(List.of(2d, 4d, 1d), RareCreatures.visible(alive, true, 3).stream()
                .map(RareCreature::distance).toList());
        assertEquals(2, RareCreatures.visible(alive, false, 4).size());
    }

    @Test
    void hydraPhaseAndReplacementKeepOneTimerAndAnnouncement() {
        read(0, mob(1, "Water Hydra", 2, 100));
        read(1600, mob(1, "Water Hydra", 2, 100));
        assertEquals(1, tracker.drain().size());
        assertTrue(read(1800).getFirst().box().isEmpty());
        var alive = read(2100, mob(2, "Water Hydra", 4, 50));
        assertEquals(1, alive.size());
        assertEquals(START, alive.getFirst().firstSeen());
        assertEquals(50, alive.getFirst().health().orElseThrow());
        read(4000, mob(2, "Water Hydra", 4, 49));
        assertTrue(tracker.drain().isEmpty());
    }

    @Test
    void overlappingHydraBodiesDoNotCreateAnotherAlert() {
        Mob original = mob(1, "Water Hydra", 3, 100);
        Mob replacement = mob(2, "Water Hydra", 2, 50);
        read(0, original);
        read(1600, original);
        assertEquals(1, tracker.drain().size());
        assertEquals(1, read(1800, replacement, original).size());
        assertEquals(START, read(2000, replacement).getFirst().firstSeen());
        read(4000, replacement);
        assertTrue(tracker.drain().isEmpty());
    }

    @Test
    void timerWarningAndExpiryAreOnceOnly() {
        tracker.configure("legendary", 2);
        tracker.caught(JAWBUS, 1, START);
        assertEquals(120, read(0, jaw(1, 1)).getFirst().seconds());
        tracker.drain();
        tracker.advance(START.plusSeconds(60));
        tracker.advance(START.plusSeconds(61));
        assertEquals(List.of(new RareCreatures.Soon(JAWBUS, 60)), tracker.drain());
        assertEquals(0, tracker.alive(START.plusSeconds(122)).getFirst().seconds());
        assertTrue(read(120000, jaw(1, 1)).isEmpty());
        assertTrue(read(121000, jaw(1, 1)).isEmpty());
        assertEquals(List.of(new RareCreatures.Gone(JAWBUS, true, "despawned", 120)), tracker.drain());
    }

    @Test
    void lowHealthAndFiveContinuousSecondsMissingNearby() {
        read(0, jaw(1, 1), jaw(2, 2));
        read(2000, mob(1, JAWBUS.name(), 1, 2), jaw(2, 2));
        tracker.drain();
        read(3000, mob(1, JAWBUS.name(), 1, 1));
        assertEquals(List.of(new RareCreatures.Gone(JAWBUS, false, "killed", 3)), tracker.drain());
        tracker.snapshot(List.of(), Optional.of(new Vec3(30, 64, 0)), START.plusSeconds(6));
        read(8000);
        assertEquals(1, read(12999).size());
        assertTrue(read(13000).isEmpty());
        assertEquals(List.of(new RareCreatures.Gone(JAWBUS, false, "gone", 13)), tracker.drain());
    }

    @Test
    void resetDiscardsClaimsAndCreatures() {
        tracker.caught(JAWBUS, 2, START);
        read(100, jaw(1, 1));
        tracker.clear();
        assertFalse(tracker.tracking());
        assertTrue(tracker.drain().isEmpty());
        assertFalse(read(200, jaw(1, 1)).getFirst().own());
    }

    @Test
    void freshCreaturesCountDownTheirImmunity() {
        tracker.configure("legendary", 6);
        read(0);
        assertEquals(5, read(200, mob(1, "Thunder", 3, 100)).getFirst().immune());
        assertEquals(1, read(4300, mob(1, "Thunder", 3, 100)).getFirst().immune());
        tracker.drain();
        assertEquals(0, read(5200, mob(1, "Thunder", 3, 100)).getFirst().immune());
        var thunder = SeaCreatureCatalog.byKey("thunder").orElseThrow();
        assertTrue(tracker.drain().contains(new RareCreatures.Vulnerable(thunder)));
        // Damage ends it early. An old, far or already hurt body never starts one.
        assertEquals(5, read(6000, mob(2, "Yeti", 3, 100)).getLast().immune());
        assertEquals(0, read(6200, mob(2, "Yeti", 3, 80)).getLast().immune());
        assertEquals(0, read(7000, mob(3, "Nessie", 40, 100)).getLast().immune());
        assertEquals(0, read(8000, mob(4, "Titanoboa", 2, 100)).getFirst().immune());
        tracker.clear();
        assertEquals(0, read(9000, mob(5, "Thunder", 3, 100)).getFirst().immune());
    }

    @Test
    void aNameListReplacesTheRarityAndMinusLeavesOneOut() {
        tracker.configure("legendary", 6, "jawbus, Taurus");
        assertEquals(2, read(0, jaw(1, 1), mob(2, "Taurus", 2, 100), mob(3, "Thunder", 3, 100)).size());
        tracker.configure("legendary", 6, "-thunder");
        assertEquals(List.of("Lord Jawbus"), read(100, jaw(1, 1), mob(2, "Taurus", 2, 100), mob(3, "Thunder", 3, 100))
                .stream().map(c -> c.species().name()).toList());
    }

    @Test
    void whatHatchesFromYourCocoonIsYours() {
        tracker.caught(JAWBUS, 1, START);
        read(100, jaw(1, 4));
        read(2000, mob(1, JAWBUS.name(), 5, 0));
        tracker.cocooned(JAWBUS, START.plusMillis(2100));
        read(4000);
        var hatched = read(8500, jaw(2, 5), jaw(3, 11));
        assertEquals(List.of(true, false), hatched.stream().map(RareCreature::own).toList());
    }
}
