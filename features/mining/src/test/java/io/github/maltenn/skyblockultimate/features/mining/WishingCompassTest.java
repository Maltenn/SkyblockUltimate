package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.mining.CompassSolver.Ray;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WishingCompassTest {
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);
    private static final Vec3 TARGET = new Vec3(600, 100, 400);
    private static final Vec3 A = TARGET.add(-100, 0, 0);
    private static final Vec3 B = TARGET.add(0, 0, -100);
    private static final Ray FIRST = new Ray(A, EAST);
    private static final Ray SECOND = new Ray(B, SOUTH);
    private static final String ISLAND = MiningTab.CRYSTAL_HOLLOWS;
    private static final String ITEM = "WISHING_COMPASS";

    @Test
    void noisyTrailRejectsBystandersAndNeedsEightPoints() {
        List<Vec3> points = new ArrayList<>();
        for (int i = 0; i < 24; i++) points.add(A.add(0, 10, i));
        assertTrue(CompassSolver.fit(A, points).isEmpty());
        for (int i = 0; i < 7; i++) points.add(A.add(i, 0, 0));
        assertTrue(CompassSolver.fit(A, points).isEmpty());
        for (int i = 7; i < 25; i++) {
            points.add(A.add(i, 0.1 * Math.sin(i), 0.1 * Math.cos(i)));
            points.add(A.add(i, 7, 8));
        }
        assertTrue(CompassSolver.fit(A, points).orElseThrow().direction().distanceTo(EAST) < 0.01);
    }

    @Test
    void skewMidpointAndRefinement() {
        assertEquals(TARGET, CompassSolver.solve(List.of(FIRST, SECOND), 12).orElseThrow().point());
        Ray skew = new Ray(B.add(0, 8, 0), SOUTH);
        var two = CompassSolver.solve(List.of(FIRST, skew), 12).orElseThrow();
        assertEquals(TARGET.add(0, 4, 0), two.point());
        assertEquals(4, two.error());
        assertTrue(CompassSolver.solve(List.of(FIRST, skew), 3).isEmpty());
        Ray third = new Ray(TARGET.add(-40, 4, -40), new Vec3(1, 0, 1));
        assertTrue(CompassSolver.solve(List.of(FIRST, skew, third), 12).orElseThrow().error() < two.error());
    }

    @Test
    void rejectsPoorGeometryAndClampsOutsideMap() {
        for (Ray bad : List.of(new Ray(B, EAST), new Ray(B, new Vec3(1, 0, 0.02)),
                new Ray(A.add(2, 0, 1), SOUTH), new Ray(B.add(0, 30, 0), SOUTH))) {
            assertTrue(CompassSolver.solve(List.of(FIRST, bad), 12).isEmpty());
        }
        var result = CompassSolver.solve(List.of(new Ray(new Vec3(500, 200, 100), EAST),
                new Ray(new Vec3(900, 200, 50), SOUTH)), 12).orElseThrow();
        assertEquals(new Vec3(823, 188, 202), result.point());
    }

    @Test
    void zonesAndHints() {
        Optional<Boolean> unknown = Optional.empty();
        Vec3 jungle = new Vec3(400, 100, 400);
        var temple = CompassSolver.destination(jungle, Optional.of(true), unknown);
        assertEquals("Jungle Temple", temple.name());
        assertEquals(new Vec3(343, 136, 379), temple.point());
        assertEquals("Jungle Temple / Odawa", CompassSolver.destination(jungle, unknown, unknown).name());
        assertEquals("Odawa", CompassSolver.destination(jungle, Optional.of(false), unknown).name());
        Vec3 goblin = jungle.add(0, 0, 200);
        assertEquals("Goblin Queen's Den", CompassSolver.destination(goblin, unknown, Optional.of(true)).name());
        assertEquals("King Yolkar", CompassSolver.destination(goblin, unknown, Optional.of(false)).name());
        assertEquals("Lost Precursor City", CompassSolver.destination(TARGET.add(0, 0, 200), unknown, unknown).name());
        assertEquals("Khazad-dum", CompassSolver.destination(TARGET.add(0, -50, 0), unknown, unknown).name());
        // All five crystals found: it leads to the Nucleus, whatever is in the bag.
        assertEquals("Crystal Nucleus", CompassSolver.destination(new Vec3(513, 107, 551), unknown, unknown).name());
        assertEquals("Crystal Nucleus", CompassSolver.destination(new Vec3(500, 107, 500), Optional.of(true), unknown).name());
    }

    @TempDir Path folder;
    private long now;
    private ReplayHarness harness;
    private Values values;
    private int watches;

    private void start(boolean available) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.services().setParticles(new Particles() {
            @Override public boolean available() { return available; }
            @Override public Subscription watch(Set<String> types) {
                assertEquals(Set.of(WishingCompass.PARTICLE), types);
                watches++;
                return () -> watches--;
            }
        });
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, ISLAND, null));
        server("m1A");
        assertEquals("idle", values.get(WishingCompass.STATE).orElseThrow());
    }

    private void server(String id) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + id))));
    }

    private void use(String id, Vec3 eye, Vec3 look) {
        SkyblockItem item = new SkyblockItem(id, Optional.of("one"), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        harness.kernel().events().post(new ItemUsed(item, eye, look, now));
    }

    private void trail(Vec3 eye, Vec3 dir, int n) {
        for (int i = 1; i <= n; i++) {
            harness.kernel().events().post(new ParticleSeen(WishingCompass.PARTICLE,
                    eye.add(i * dir.x(), i * dir.y(), i * dir.z()), now));
        }
    }

    private void waitMillis(long ms) {
        now += ms;
        harness.ticks(2);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void actualUseRequiredAndTimeoutsReleaseWatches() {
        start(true);
        use("OTHER", A, EAST);
        trail(A, EAST, 10);
        waitMillis(3000);
        assertEquals(0L, values.get(WishingCompass.RAYS).orElseThrow());
        use(ITEM, A, SOUTH);
        trail(A, EAST, 7);
        waitMillis(1999);
        assertEquals(1, watches);
        waitMillis(1);
        assertEquals(0, watches);
        assertEquals("Trail lost, use it again", values.get(WishingCompass.HINT).orElseThrow());
        use(ITEM, A, SOUTH);
        trail(A, EAST, 10);
        waitMillis(1500);
        trail(A, EAST, 10);
        waitMillis(1500);
        assertEquals(1L, values.get(WishingCompass.RAYS).orElseThrow());
        assertEquals(0, watches);
        server("m2B");
        assertEquals(0L, values.get(WishingCompass.RAYS).orElseThrow());
    }

    @Test
    void solvesRefinesAndClearsOwnedOutput() {
        start(true);
        List<Id> fired = new ArrayList<>();
        harness.services().triggers().listenAll((id, fields) -> fired.add(id));
        for (Ray ray : List.of(FIRST, SECOND, new Ray(A.add(30, 0, 0), EAST))) {
            use(ITEM, ray.eye(), SOUTH);
            trail(ray.eye(), ray.direction(), 12);
            waitMillis(2000);
        }
        assertEquals("Mines of Divan", values.get(WishingCompass.TARGET).orElseThrow());
        assertEquals(3L, values.get(WishingCompass.RAYS).orElseThrow());
        assertEquals(1, harness.alerts().size());
        assertTrue(fired.containsAll(List.of(Id.of("mining.compass_solved"), Id.of("mining.compass_refined"))));
        assertEquals(1, harness.services().waypoints().on(ISLAND).size());
        assertTrue(harness.services().waypoints().savedOn(ISLAND).isEmpty());
        assertEquals(3, harness.services().worldShapes().shapes().size());
        harness.kernel().settings().set(WishingCompass.BEAM, false);
        assertEquals(1, harness.services().worldShapes().shapes().size());
        harness.accept(new Facts.Chat(GameText.of("The Wishing Compass can't seem to locate anything!"), false));
        assertTrue(fired.contains(Id.of("mining.compass_failed")));
        assertEquals("idle", values.get(WishingCompass.STATE).orElseThrow());
        assertTrue(harness.services().waypoints().on(ISLAND).isEmpty());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void areaChangeAndLeavingIslandClearPendingWork() {
        start(true);
        use(ITEM, A, EAST);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ Jungle"))));
        assertEquals(0, watches);
        assertEquals("idle", values.get(WishingCompass.STATE).orElseThrow());
        use(ITEM, A, EAST);
        assertEquals(1, watches);
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        assertEquals(0, watches);
        assertTrue(values.get(WishingCompass.STATE).isEmpty());
    }

    @Test
    void aimUsesFirstEyeAndSecondLook() {
        start(false);
        use(ITEM, A, SOUTH);
        assertEquals("Aim along the trail", values.get(WishingCompass.HINT).orElseThrow());
        waitMillis(4900);
        use(ITEM, B, EAST);
        use(ITEM, B, EAST);
        waitMillis(500);
        use(ITEM, A, SOUTH);
        assertEquals("solved", values.get(WishingCompass.STATE).orElseThrow());
        assertEquals(600L, values.get(WishingCompass.X).orElseThrow());
        assertEquals(400L, values.get(WishingCompass.Z).orElseThrow());
        assertEquals(0, watches);
        assertEquals(100L, values.get(WishingCompass.DISTANCE).orElseThrow());
        harness.services().triggers().fire(Id.of("mining.compass_reset"), Map.of());
        assertEquals(0L, values.get(WishingCompass.RAYS).orElseThrow());
    }

    private String row() {
        return MiningTest.plain(MiningHud.content(values)).lines().filter(line -> line.startsWith("Compass "))
                .findFirst().orElse("");
    }

    @Test
    void thePanelFollowsEachUseUntilTheLobbyChanges() {
        start(true);
        assertEquals("", row());
        use(ITEM, A, SOUTH);
        assertEquals("Compass Following the trail", row());
        trail(A, EAST, 12);
        waitMillis(2000);
        assertEquals("Compass Use again 8+ blocks away", row());
        use(ITEM, B, SOUTH);
        trail(B, SOUTH, 12);
        waitMillis(2000);
        assertEquals("Compass Mines of Divan · 100 m · ±0 m", row());
        // A third use that shows no trail keeps the answer.
        use(ITEM, B, SOUTH);
        assertEquals("Compass Following the trail", row());
        waitMillis(2000);
        assertEquals("Compass Mines of Divan · 100 m · ±0 m", row());
        server("m2B");
        assertEquals("", row());
    }

    @Test
    void thePanelIsEmptyAgainAfterAWarp() {
        start(true);
        use(ITEM, A, SOUTH);
        trail(A, EAST, 12);
        waitMillis(2000);
        String profile = "691d6a3b-23ea-4541-80b5-771facc73b16";
        harness.warp("mini13A", ISLAND, "Apple", profile);
        assertEquals("", row());
        assertEquals(0, watches);
        // The use before the warp was in another lobby, where the target lies elsewhere.
        use(ITEM, B, SOUTH);
        trail(B, SOUTH, 12);
        waitMillis(2000);
        assertEquals("Compass Use again 8+ blocks away", row());
        harness.warp("mini14A", "hub", "Apple", profile);
        assertEquals("", row());
    }

    @Test
    void thePanelSaysWhyNothingCanBeTraced() {
        start(false);
        use(ITEM, A, EAST);
        assertEquals("Compass Aim along the trail", row());
        harness.kernel().settings().set(WishingCompass.AIM, false);
        server("m2B");
        use(ITEM, A, EAST);
        assertEquals("Compass Cannot read the particles", row());
    }
}
