package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.CommissionRoute.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommissionRouteTest {
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private ReplayHarness harness;
    private Settings settings;
    private Waypoints waypoints;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(10, 100, 0);
    private int asked;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.session().values();
        settings = harness.kernel().services().get(Settings.class);
        waypoints = harness.services().waypoints();
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() {
                asked++;
                return Optional.of(feet);
            }
        });
        for (String event : List.of("learned", "changed", "arrived")) {
            harness.services().triggers().listen(Id.of("mining.commission_route_" + event), data -> events.add(event));
        }
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location(MINES);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), harness.errors());
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void tab(String... lines) {
        var entries = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Commissions:"));
        for (String line : lines) entries.add(" " + line);
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    private void visit(String name, int x) {
        feet = new Vec3(x, 100, 0);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ " + name))));
        now += 3100;
        harness.ticks(10);
    }

    private List<String> markers() {
        return waypoints.on(MINES).stream().filter(w -> !waypoints.savedOn(MINES).contains(w))
                .map(Waypoint::name).sorted().toList();
    }

    @Test
    void learnsGroupsAndReplacesCompletedStopImmediately() {
        visit("Royal Mines", 110);
        visit("Lava Springs", 10);
        tab("Royal Mines Titanium: 10%", "Lava Springs Mithril: 42%", "Lava Springs Titanium: 10%");
        harness.ticks(20);
        assertEquals(List.of("learned", "learned", "changed", "arrived"), events);
        assertEquals(List.of("1 Lava Springs", "2 Royal Mines"), markers());
        var label = (Shape.Label) harness.services().worldShapes().shapes().getFirst();
        assertTrue(label.throughWalls() && label.showDistance());
        assertEquals("Mithril 42%, Titanium 10%", label.text());
        waypoints.put(MINES, new Waypoint("King", 25, 100, 0, -1));
        tab("Royal Mines Titanium: 10%", "Lava Springs Mithril: DONE");
        assertEquals(List.of("1 Hand in", "2 Royal Mines"), markers());
        assertTrue(values.get(RETURNING).orElseThrow());
        pigeon(true);
        assertEquals(List.of("1 Royal Mines"), markers());
        pigeon(false);
        assertEquals(List.of("1 Hand in", "2 Royal Mines"), markers());
        settings.set(PIGEON, true);
        assertEquals(List.of("1 Royal Mines"), markers());
        location(MiningTab.CRYSTAL_HOLLOWS);
        assertTrue(markers().isEmpty());
        assertTrue(values.get(ROUTE).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void unknownAndPlacelessThenPlayerCorrection() {
        tab("Star Sentry Puncher: 1%");
        assertEquals(0L, values.get(UNKNOWN).orElseThrow());
        assertEquals(1L, values.get(PLACELESS).orElseThrow());
        assertTrue(markers().isEmpty());
        tab("Royal Mines Titanium: 10%");
        assertEquals(172, waypoints.on(MINES).getLast().x(), "the bundled place until the player was there");
        assertEquals(List.of("changed"), events);
        visit("Royal Mines", 100);
        assertTrue(events.contains("learned"), "" + events);
        waypoints.put(MINES, new Waypoint("cr royal mines", 35, 100, 0, -1));
        assertEquals(35, waypoints.on(MINES).getLast().x());
        settings.set(LABELS, false);
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        assertEquals(List.of("1 Royal Mines"), markers());
        settings.set(MARKERS, false);
        assertTrue(markers().isEmpty());
        assertEquals("Royal Mines", values.get(NEXT).orElseThrow());
        tab("Royal Mines Titanium: 100%");
        assertTrue(values.get(ROUTE).isEmpty());
    }

    @Test
    void emissariesOnlyOnceTheyTakeCommissions() {
        feet = new Vec3(-74, 154, -20);
        var finished = harness.services().trackers().tracker(Commissions.TRACKER);
        tab("Royal Mines Titanium: DONE");
        assertEquals(129, waypoints.on(MINES).getLast().x(), "the King always does");
        finished.add("done", 5);
        tab("Royal Mines Titanium: DONE", "Royal Mines Mithril: DONE");
        assertEquals(129, waypoints.on(MINES).getLast().x(), "two of the first five still to hand in");
        finished.add("done", 2);
        tab("Royal Mines Titanium: DONE");
        assertEquals(-74, waypoints.on(MINES).getFirst().x(), "Carlton is next to the player");
        tab("Tungsten Collector: DONE");
        assertEquals(236, waypoints.on(MINES).getLast().z(), "Lissandra");
    }

    private void tier(int tier) {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Mountain"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(18, "minecraft:lime_stained_glass_pane", null, tier,
                GameText.of("Tier " + tier), List.of(GameText.of("UNLOCKED"))),
                new SlotItem(9, "minecraft:yellow_stained_glass_pane", null, tier + 1,
                        GameText.of("Tier " + (tier + 1)), List.of(GameText.of("LOCKED"))))));
        harness.accept(new Facts.MenuClosed(1));
        harness.ticks(10);
    }

    @Test
    void whoIsHotm3GoesToAnEmissaryFromTheFirstDay() {
        feet = new Vec3(-74, 154, -20);
        tier(2);
        tab("Royal Mines Titanium: DONE");
        assertEquals(129, waypoints.on(MINES).getLast().x(), "the King");
        tier(3);
        tab("Royal Mines Titanium: DONE", "Royal Mines Mithril: 5%");
        assertEquals(-74, waypoints.on(MINES).getFirst().x(), "Carlton is next to the player");
    }

    @Test
    void hollowsAndMineshaftScope() {
        location(MiningTab.CRYSTAL_HOLLOWS);
        tab("Yog Slayer: 5%");
        assertEquals("Magma Fields", values.get(NEXT).orElseThrow());
        assertEquals(513, waypoints.on(MiningTab.CRYSTAL_HOLLOWS).getFirst().x());
        location(MiningTab.MINESHAFT);
        tab("Yog Slayer: 5%");
        assertTrue(waypoints.on(MiningTab.CRYSTAL_HOLLOWS).isEmpty());
        assertTrue(values.get(STOPS).isEmpty());
    }

    @Test
    void handInSelectsOneEligibleNpcAndLimitOnlyAffectsMarkers() {
        waypoints.put(MINES, new Waypoint("King", 60, 100, 0, -1));
        waypoints.put(MINES, new Waypoint("Emissary Lilith", 15, 100, 0, -1));
        waypoints.put(MINES, new Waypoint("Lissandra", 95, 100, 0, -1));
        waypoints.put(MINES, new Waypoint("Glacite Onyx", 50, 100, 0, -1));
        tab("Royal Mines Titanium: DONE");
        assertEquals(15, waypoints.on(MINES).getLast().x());
        assertEquals(List.of("1 Hand in"), markers());
        assertTrue(harness.services().worldShapes().shapes().isEmpty(), "no list of what is done over the NPC");
        tab("Tungsten Collector: DONE", "Onyx Collector: 15%");
        assertEquals(List.of("1 Glacite Onyx", "2 Hand in"), markers());
        assertEquals(95, waypoints.on(MINES).getLast().x());
        settings.set(MAX, 1L);
        assertEquals(List.of("1 Glacite Onyx"), markers());
        assertEquals(2L, values.get(STOPS).orElseThrow());
        settings.set(HAND_IN, false);
        assertFalse(values.get(RETURNING).orElseThrow());
    }

    @Test
    void movementAndArrivalBetweenReplans() {
        waypoints.put(MINES, new Waypoint("Royal Mines", 30, 100, 0, -1));
        waypoints.put(MINES, new Waypoint("Lava Springs", 110, 100, 0, -1));
        tab("Royal Mines Mithril: 1%", "Lava Springs Titanium: 1%");
        events.clear();
        feet = new Vec3(22, 100, 0);
        harness.ticks(20);
        assertEquals(9L, values.get(DISTANCE).orElseThrow());
        assertEquals(List.of("arrived"), events);
        feet = new Vec3(85, 100, 0);
        harness.ticks(10);
        assertEquals(List.of("arrived", "changed"), events);
        assertEquals("Lava Springs", values.get(NEXT).orElseThrow());
    }

    /** Another guide led once: the route is looked at again when it rests, not every half second from then on. */
    @Test
    void theRouteRestsAfterAnotherGuide() {
        tab("Royal Mines Mithril: 1%", "Lava Springs Titanium: 1%");
        harness.ticks(20);
        int quiet = asked;
        harness.ticks(200);
        quiet = asked - quiet;
        var other = harness.kernel().services().get(GuideLines.class).join(Id.of("test.guide"), GuideLines.Rank.ESCAPE, () -> { });
        assertTrue(other.lead(true));
        tab("Royal Mines Mithril: 2%", "Lava Springs Titanium: 1%");
        harness.ticks(20);
        other.close();
        harness.ticks(20);
        int after = asked;
        harness.ticks(200);
        assertEquals(quiet, asked - after);
    }

    private boolean line() {
        return harness.services().worldShapes().shapes().stream().anyMatch(Shape.Line.class::isInstance);
    }

    private void go(double x, double y, double z) {
        feet = new Vec3(x, y, z);
        now += 500;
        harness.ticks(10);
    }

    /** As in the recordings of 2026-12-30: the player teleports up, comes to the stop, runs through it and out behind. */
    @Test
    void theLineDoesNotBlink() {
        var paths = harness.kernel().services().get(WalkedPaths.class);
        paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        feet = new Vec3(26.5, 119, 268.5);
        tab("Glacite Collector: 10%");
        assertEquals(List.of("1 Glacite Glacite"), markers());
        for (int i = 0; i < 100 && !line(); i++) {
            java.util.concurrent.locks.LockSupport.parkNanos(20_000_000);
            go(26.5, 119, 268.5);
        }
        assertTrue(line());
        go(26.5, 133, 268.5);
        assertTrue(line(), "in the air for a moment");
        for (int i = 0; i < 5; i++) go(26.5, 133, 268.5);
        assertFalse(line(), "no way from up there");
        go(26.5, 119, 268.5);
        assertTrue(line());
        go(49, 115, 277);
        assertFalse(line(), "there");
        go(34, 117, 271);
        assertFalse(line(), "through it, not away from it");
        assertEquals(1, events.stream().filter("arrived"::equals).count());
        go(26.5, 119, 268.5);
        assertTrue(line(), "left");
    }

    private void pigeon(boolean carried) {
        var item = new io.github.maltenn.skyblockultimate.api.item.SkyblockItem("ROYAL_PIGEON", java.util.Optional.empty(),
                "Royal Pigeon", List.of(), 1, java.util.Optional.empty(), "", false, java.util.Optional.empty(), 0, 0, false,
                java.util.Map.of(), java.util.Map.of(), List.of(), java.util.Optional.empty(), java.util.Map.of());
        harness.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.InventorySnapshot(
                carried ? java.util.Map.of(8, item) : java.util.Map.of()));
    }
}
