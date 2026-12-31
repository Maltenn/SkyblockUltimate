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
    void corruptedCreaturesCount() {
        var found = read(0, mob(1, "aCorrupted Lord Jawbusa", 5, 100)).getFirst();
        assertEquals(JAWBUS, found.species());
    }

    @Test
    void immunityCountsOnlyWhenTheSpawnWasSeen() {
        Species thunder = SeaCreatureCatalog.byKey("thunder").orElseThrow();
        // Already here on the first read, so nobody knows how old it is.
        assertEquals(0, read(0, mob(1, "Thunder", 5, 100)).getFirst().immune());
        tracker.caught(thunder, 1, START.plusMillis(1000));
        assertEquals(List.of(5L, 0L), read(1100, mob(1, "Thunder", 5, 100), mob(2, "Thunder", 3, 100)).stream()
                .map(RareCreature::immune).toList());
        assertEquals(4, read(2200, mob(2, "Thunder", 3, 100)).getFirst().immune());
        // Somebody else's: full health, close, and after the first two seconds here.
        assertEquals(List.of(3L, 5L, 0L, 0L), read(3200, mob(2, "Thunder", 3, 100), mob(3, "Yeti", 8, 100),
                mob(4, "Yeti", 9, 60), mob(5, "Yeti", 30, 100)).stream()
                .filter(c -> c.species() != thunder || c.own()).map(RareCreature::immune).toList());
        // A hit that counts ends it early. Lord Jawbus never has it.
        assertEquals(0, read(3300, mob(2, "Thunder", 3, 90)).getFirst().immune());
        tracker.caught(JAWBUS, 1, START.plusMillis(3400));
        assertEquals(0, read(3500, jaw(6, 2)).stream().filter(c -> c.species() == JAWBUS).findFirst()
                .orElseThrow().immune());
        assertEquals(0, read(8200, mob(3, "Yeti", 8, 100)).stream().filter(c -> c.distance() == 8).findFirst()
                .orElseThrow().immune());
        tracker.clear();
        assertEquals(0, read(9000, mob(7, "Yeti", 5, 100)).getFirst().immune());
    }

    private static Mob follower(int id, double x, long hp) {
        return mob(id, JawbusShield.FOLLOWER, x, hp);
    }

    private String next(Instant now) {
        return tracker.fights(now).getFirst().shield();
    }

    @Test
    void jawbusIsShieldedWhileHisFollowersLive() {
        Mob low = mob(1, JAWBUS.name(), 5, 58);
        assertEquals("", read(0, jaw(1, 5)).getFirst().shield());
        assertEquals("", next(START));
        assertEquals("", read(100, mob(1, JAWBUS.name(), 5, 64)).getFirst().shield());
        assertEquals("shield near 60", next(START.plusMillis(100)));
        // One that belongs to a fight further off is not his.
        assertEquals("", read(200, low, follower(9, 25, 100)).getFirst().shield());
        assertEquals("shielded · 2 followers", read(300, low, follower(2, 6, 100), follower(3, 4, 100)).getFirst().shield());
        assertEquals("shielded · 2 followers", read(400, low, follower(2, 18, 100), follower(3, 4, 0)).getFirst().shield());
        assertEquals("shielded · 1 follower", read(1100, low, follower(2, 18, 100)).getFirst().shield());
        assertEquals("shield ends ~2s", read(1800, low).getFirst().shield());
        assertEquals("shield ends ~1s", read(2900, low).getFirst().shield());
        assertEquals("", read(3900, low).getFirst().shield());
        read(4000, mob(1, JAWBUS.name(), 5, 41));
        assertEquals("shield near 40", next(START.plusMillis(4000)));
        assertEquals("", read(4100, mob(1, "Thunder", 5, 41)).stream()
                .filter(c -> c.species() != JAWBUS).findFirst().orElseThrow().shield());
    }

    @Test
    void aFollowerOutOfSightPromisesNothing() {
        Mob low = mob(1, JAWBUS.name(), 45, 58);
        assertEquals("shielded · 1 follower", read(0, low, follower(2, 44, 100)).getFirst().shield());
        assertEquals("", read(800, low).getFirst().shield());
    }

    @Test
    void oneFollowerOutOfSightIsEnoughToPromiseNothing() {
        Mob low = mob(1, JAWBUS.name(), 28, 58);
        // Both vanish in the same moment, whichever of them is looked at last.
        read(0, low, follower(2, 28, 100), follower(3, 32, 100));
        assertEquals("", read(800, low).getFirst().shield());
        read(1000, low, follower(4, 32, 100), follower(5, 28, 100));
        assertEquals("", read(1800, low).getFirst().shield());
        // The far one is lost first, then the near one dies.
        read(2000, low, follower(6, 28, 100), follower(7, 32, 100));
        read(2700, low, follower(6, 28, 100));
        assertEquals("", read(3400, low).getFirst().shield());
        read(4000, low, follower(8, 28, 100));
        assertEquals("shield ends ~2s", read(4700, low).getFirst().shield());
    }

    @Test
    void eachFollowerBelongsToTheNearestJawbus() {
        var both = read(0, mob(1, JAWBUS.name(), 5, 58), mob(2, JAWBUS.name(), 11, 58), follower(3, 6, 100));
        assertEquals(List.of("shielded · 1 follower", ""), both.stream().map(RareCreature::shield).toList());
        tracker.clear();
        assertEquals("", read(100, mob(1, JAWBUS.name(), 5, 58)).getFirst().shield());
    }

    @Test
    void everyImmuneSpeciesIsKnown() {
        for (String key : SeaCreatureCatalog.IMMUNE) assertTrue(SeaCreatureCatalog.byKey(key).isPresent(), key);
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

    @Test
    void theCocoonOfADoubleHookNeverTakesThePlaceOfTheLivingTwin() {
        tracker.caught(JAWBUS, 2, START);
        read(100, jaw(1, 4), jaw(2, 11));
        // The line comes while both still stand. The twin at 11 is read last and lives on.
        tracker.cocooned(JAWBUS, START.plusMillis(200));
        read(400, mob(1, JAWBUS.name(), 4, 0), jaw(2, 11));
        read(600, jaw(2, 11));
        read(4000, jaw(2, 11));
        var hatched = read(6500, jaw(2, 11), jaw(3, 4), jaw(4, 12));
        assertEquals(List.of(4.0, 11.0, 12.0), hatched.stream().map(RareCreature::distance).toList());
        assertEquals(List.of(true, true, false), hatched.stream().map(RareCreature::own).toList());
    }
}
