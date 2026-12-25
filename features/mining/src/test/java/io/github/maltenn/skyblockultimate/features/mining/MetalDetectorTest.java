package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MetalDetectorTest {
    private static final Vec3 TARGET = new Vec3(500, 31, 450);
    private static final String ISLAND = MiningTab.CRYSTAL_HOLLOWS;
    @TempDir Path folder;
    private long now;
    private ReplayHarness harness;
    private Values values;
    private Vec3 feet = TARGET;
    private final List<Map<String, Object>> solved = new ArrayList<>();
    private final List<Map<String, Object>> found = new ArrayList<>();

    private void start(boolean available) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        if (available) harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        harness.services().triggers().listen(Id.of("mining.metal_solved"), solved::add);
        harness.services().triggers().listen(Id.of("mining.metal_found"), found::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, ISLAND, null));
        server("m1A");
    }

    private void server(String id) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + id))));
    }

    private void bar(double meters) {
        harness.accept(new Facts.Chat(GameText.of("395/3,143     TREASURE: " + meters + "m"), true));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void stand(Vec3 p, double meters) {
        feet = p;
        harness.ticks(10);
        bar(meters);
    }

    private void solve() {
        stand(TARGET.add(42.3, 0, 0), 42.3);
        bar(42.3);
        assertEquals(1L, values.get(MetalDetector.READINGS).orElseThrow());
        stand(TARGET.add(0, 0, 30), 30);
        stand(TARGET.add(0, 5, 0), 5);
        assertEquals("solved", values.get(MetalDetector.STATE).orElseThrow());
        assertEquals(30L, values.get(MetalDetector.Y).orElseThrow());
        assertEquals(3L, solved.getFirst().get("readings"));
        assertEquals(false, solved.getFirst().get("learned"));
    }

    @Test
    void learnsFromStandaloneKeeperAndReusesOnlyFittingSpot() {
        start(true);
        solve();
        harness.accept(new Facts.Entities("self", 500, 36, 450, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.NAME_TAG, "Keeper of Gold", 510.5, 32, 456, 0, 0))));
        now = 7500;
        harness.accept(new Facts.Chat(GameText.of("You found Gemstone Powder with your Metal Detector!"), false));
        assertEquals(Map.of("seconds", 7L, "readings", 3L), found.getFirst());
        assertEquals(1L, values.get(MetalDetector.FOUND_SESSION).orElseThrow());
        assertEquals(7L, values.get(MetalDetector.LAST_SECONDS).orElseThrow());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        assertTrue(harness.services().waypoints().on(ISLAND).isEmpty());
        var tracker = harness.services().trackers().tracker(Id.of("mining_metal"));
        assertEquals("1", tracker.label("Gold|-10,-2,-6").orElseThrow());
        stand(TARGET.add(42.3, 0, 0), 42.3);
        assertEquals(2, solved.size());
        assertEquals(true, solved.getLast().get("learned"));
        assertEquals(1L, solved.getLast().get("readings"));
        assertEquals(30L, solved.getLast().get("y"));
    }

    private void see(Facts.SeenEntity... tags) {
        harness.accept(new Facts.Entities("self", feet.x(), feet.y(), feet.z(), List.of(tags)));
    }

    private static Facts.SeenEntity keeper(int id, String gem, double x, double y, double z) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, "Keeper of " + gem, x, y, z, 0, 0);
    }

    @Test
    void bundledChestSolvesInOneReadOnceAKeeperIsSeen() {
        start(true);
        // Chest row -38,-22,26 of a centre at 500, 60, 450. The Gold Keeper stands at the centre minus 3,0,-33.
        Vec3 above = new Vec3(462, 39, 476);
        feet = above.add(30, 0, 0);
        see(keeper(1, "Gold", 497.5, 60, 483.5));
        stand(feet, 30);
        assertEquals("solved", values.get(MetalDetector.STATE).orElseThrow());
        assertEquals(462L, values.get(MetalDetector.X).orElseThrow());
        assertEquals(38L, values.get(MetalDetector.Y).orElseThrow());
        assertEquals(476L, values.get(MetalDetector.Z).orElseThrow());
        assertEquals(false, solved.getFirst().get("learned"));
        // The chest is somewhere else after all: the next read takes the mark away.
        stand(above.add(0, 0, 20), 23);
        assertTrue(values.get(MetalDetector.X).isEmpty());
    }

    @Test
    void metalPlacesNeedAgreeingKeepersAndGiveWayToOwnFinds() {
        assertEquals(0, MetalSpots.invalidRows());
        assertEquals(42, MetalSpots.bundled());
        assertTrue(MetalSpots.class.getResource("/data/mining/metal_chests.LICENSE.txt") != null);
        var centre = new Vec3(500, 60, 450);
        var all = List.of(tag("Diamond", 467, 447), tag("Lapis", 533, 453), tag("Emerald", 503, 417), tag("Gold", 497, 483));
        for (var one : all) assertEquals(centre, MetalSpots.centre(List.of(one)));
        assertEquals(centre, MetalSpots.centre(all));
        assertEquals(null, MetalSpots.centre(List.of()));
        assertEquals(null, MetalSpots.centre(List.of(all.getFirst(), tag("Gold", 498, 483))));
        var own = List.of(new Vec3(463, 39, 476));
        assertEquals(own, MetalSpots.with(own, null));
        assertEquals(42, MetalSpots.with(own, centre).size());
        // Two chests can be a block apart: finding one must not hide the other.
        var one = new Vec3(500 - 31, 60 - 21 + 1, 450 - 40);
        var known = MetalSpots.with(List.of(one), centre);
        assertEquals(42, known.size());
        assertTrue(known.contains(one.add(-1, 0, 0)));
    }

    private static NameTag tag(String gem, int x, int z) {
        return new NameTag(x, "Keeper of " + gem, new Vec3(x + .5, 60, z + .5));
    }

    @Test
    void settingsAndLobbyResetCleanUpMarkers() {
        start(true);
        solve();
        assertEquals(3, harness.services().worldShapes().shapes().size());
        assertEquals(1, harness.services().waypoints().on(ISLAND).size());
        harness.kernel().settings().set(MetalDetector.WAYPOINT, false);
        harness.kernel().settings().set(MetalDetector.BEAM, false);
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        assertTrue(harness.services().waypoints().on(ISLAND).isEmpty());
        harness.kernel().settings().set(MetalDetector.WAYPOINT, true);
        server("m2B");
        assertEquals("idle", values.get(MetalDetector.STATE).orElseThrow());
        assertTrue(values.get(MetalDetector.X).isEmpty());
        assertTrue(harness.services().waypoints().on(ISLAND).isEmpty());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void movingAndWrongItemAreIgnored() {
        start(true);
        for (int i = 0; i < 10; i++) {
            feet = feet.add(1, 0, 0);
            harness.ticks(1);
        }
        bar(10);
        assertEquals("Stand still", values.get(MetalDetector.HINT).orElseThrow());
        assertTrue(values.get(MetalDetector.READINGS).isEmpty());
        try (var held = values.publish(SkyblockValues.HELD_ITEM)) {
            held.set(item("OTHER"));
            stand(feet, 10);
            assertTrue(values.get(MetalDetector.READINGS).isEmpty());
            held.set(item("DWARVEN_METAL_DETECTOR"));
            stand(TARGET, 1);
            assertEquals(5, harness.services().worldShapes().shapes().size());
            harness.kernel().settings().set(MetalDetector.CANDIDATES, false);
            assertTrue(harness.services().worldShapes().shapes().isEmpty());
        }
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), "", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void toolsRearmOnlyAfterLosingOne() {
        start(true);
        List<String> inventory = new ArrayList<>(List.of("DWARVEN_LAPIS_SWORD", "DWARVEN_GOLD_HAMMER",
                "DWARVEN_DIAMOND_AXE", "DWARVEN_EMERALD_HAMMER"));
        harness.services().setInventory(match -> inventory.stream().map(MetalDetectorTest::item).anyMatch(match));
        List<Map<String, Object>> tools = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.metal_all_tools"), tools::add);
        stand(TARGET, 1);
        bar(1);
        assertEquals(1, tools.size());
        String removed = inventory.removeLast();
        bar(1);
        inventory.add(removed);
        bar(1);
        assertEquals(2, tools.size());
    }

    @Test
    void contradictionsAndExplicitResetsStartFresh() {
        start(true);
        List<Map<String, Object>> failures = new ArrayList<>();
        harness.services().triggers().listen(Id.of("mining.metal_failed"), failures::add);
        stand(TARGET, 1);
        bar(42);
        assertEquals(List.of(Map.of("reason", "restarted")), failures);
        assertEquals(1L, values.get(MetalDetector.READINGS).orElseThrow());
        harness.services().triggers().fire(Id.of("mining.metal_reset"), Map.of());
        assertEquals("idle", values.get(MetalDetector.STATE).orElseThrow());
        stand(TARGET, 1);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ Jungle"))));
        assertEquals("idle", values.get(MetalDetector.STATE).orElseThrow());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        harness.accept(new Facts.Location("mini13A", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(MetalDetector.STATE).isEmpty());
    }

    @Test
    void missingPositionIsSafe() {
        start(false);
        stand(TARGET, 1);
        assertEquals("unavailable", values.get(MetalDetector.STATE).orElseThrow());
        assertEquals("Cannot read your position", values.get(MetalDetector.HINT).orElseThrow());
    }

    private String panel() {
        return MiningTest.plain(MiningHud.content(values));
    }

    @Test
    void thePanelCountsSpotsThenShowsTheDistance() {
        start(true);
        assertFalse(panel().contains("Treasure"), panel());
        stand(TARGET.add(42.3, 0, 0), 42.3);
        long spots = values.get(MetalDetector.SPOTS).orElseThrow();
        assertEquals("narrowing", values.get(MetalDetector.STATE).orElseThrow());
        assertTrue(panel().contains("Treasure " + spots + " possible spots · 1 reading\n"), panel());
        stand(TARGET.add(0, 0, 30), 30);
        stand(TARGET.add(0, 5, 0), 5);
        assertEquals("solved", values.get(MetalDetector.STATE).orElseThrow());
        assertTrue(panel().matches("(?s).*Treasure \\d+ m.*"), panel());
        assertFalse(panel().contains("possible spots"), panel());
    }

    @Test
    void canStopOnceAllFourToolsAreFound() {
        start(true);
        harness.kernel().settings().set(MetalDetector.STOP, true);
        List<String> inventory = new ArrayList<>(List.of("DWARVEN_LAPIS_SWORD", "DWARVEN_GOLD_HAMMER",
                "DWARVEN_DIAMOND_AXE"));
        harness.services().setInventory(match -> inventory.stream().map(MetalDetectorTest::item).anyMatch(match));
        solve();
        inventory.add("DWARVEN_EMERALD_HAMMER");
        bar(5);
        assertEquals("done", values.get(MetalDetector.STATE).orElseThrow());
        assertTrue(values.get(MetalDetector.DISTANCE).isEmpty());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        inventory.clear();
        stand(TARGET.add(0, 0, 30), 30);
        assertEquals(1L, values.get(MetalDetector.READINGS).orElseThrow());
    }

    @Test
    void saysHowLongATreasureTook() {
        start(true);
        harness.kernel().settings().set(MetalDetector.CHAT, true);
        solve();
        now = 7500;
        harness.accept(new Facts.Chat(GameText.of("You found Gemstone Powder with your Metal Detector!"), false));
        assertTrue(harness.alerts().getLast().endsWith("Treasure found in 7s"), harness.alerts().toString());
    }
}
