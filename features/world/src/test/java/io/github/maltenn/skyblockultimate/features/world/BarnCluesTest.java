package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BarnClues.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BarnCluesTest {
    private static final String CAVE = BarnPatterns.HINT.examples().getFirst();
    private static final String ASK = BarnPatterns.WANT.examples().getFirst();
    private final List<Map<String, Object>> hints = new ArrayList<>(), arrivals = new ArrayList<>(), wants = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Waypoints waypoints;
    private Vec3 feet = new Vec3(.5, 70.5, .5);
    private SkyblockItem stack;
    private int queries;
    private Instant now = Instant.EPOCH;

    private void start(boolean positioned) throws IOException {
        // The Cave at a round place, or with nothing known about it; the other places stay as they are.
        play(TreasureHints.csv(TreasureHintsTest.fixture(positioned ? "42,70,0,WIKI,test" : ",,,,")));
    }

    /** With null the feature as it ships. */
    private void play(TreasureHints table) {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("world.barn_clues")))
                .findFirst().orElseThrow();
        if (table != null) {
            feature = new FeatureDescriptor(feature.id(), feature.scope(), feature.rating(), feature.enabledByDefault(),
                    () -> new BarnClues(table), feature.settings());
        }
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature))).showNotices();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.services().setInventory(match -> {
            queries++;
            return stack != null && match.test(stack);
        });
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        waypoints = game.kernel().services().get(Waypoints.class);
        game.services().triggers().listen(HINT, hints::add);
        game.services().triggers().listen(ARRIVED, arrivals::add);
        game.services().triggers().listen(WANTS, wants::add);
        values.observe(Id.of("sbu.alert.line"), value -> value.ifPresent(s -> lines.add(s.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "farming_1");
    }

    @AfterEach
    void healthy() {
        if (game != null) assertEquals(List.of(), game.errors());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(new GameText(text, "§e" + text), false));
    }

    private String hud(boolean expanded) {
        var canvas = new TextCanvas(320, 120);
        game.hud().setExpanded(expanded);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void noMarker() {
        assertTrue(waypoints.on("farming_1").isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void empty() {
        noMarker();
        for (var key : List.of(PLACE, TARGET, DISTANCE, FOOD, CARRIED, BarnCard.KEY))
            assertTrue(values.get(key).isEmpty(), key.toString());
    }

    @Test
    void quietUntilKnownAndUnknownCountsOnlyInDetails() throws IOException {
        start(false);
        empty();
        chat("[NPC] Treasure Hunter: Somewhere else.");
        chat("[NPC] Hungry Hiker: The food I want is a snack.");
        empty();
        assertTrue(hints.isEmpty() && wants.isEmpty());
        chat(CAVE);
        assertEquals(Map.of("place", "Gorge cave", "known", false), hints.getFirst());
        assertEquals("Gorge cave", values.get(PLACE).orElseThrow());
        assertTrue(values.get(TARGET).isEmpty() && values.get(DISTANCE).isEmpty());
        noMarker();
        String normal = hud(false);
        assertTrue(normal.contains("Gorge cave") && normal.contains("spot unknown"), normal);
        assertFalse(normal.contains("Riddles not known"));
        String details = hud(true);
        assertTrue(details.contains("Riddles not known") && details.contains("Requests not known"), details);
        assertTrue(details.contains("treasure chest"), details);
        now = now.plusSeconds(1800);
        game.ticks(20);
        empty();
        assertEquals(0, queries);
        assertTrue(lines.isEmpty());
    }

    @Test
    void positionedArrivalAndAutomaticRemoval() throws IOException {
        start(true);
        chat(CAVE);
        assertEquals(Map.of("place", "Gorge cave", "known", true), hints.getFirst());
        assertEquals("42 70 0", values.get(TARGET).orElseThrow());
        assertEquals(42L, values.get(DISTANCE).orElseThrow());
        assertTrue(hud(false).contains("42 m"));
        var shapes = game.services().worldShapes().shapes();
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "helpers".equals(group.category())));
        assertEquals(3, shapes.size());
        assertInstanceOf(Shape.Beam.class, shapes.get(0));
        assertInstanceOf(Shape.Label.class, shapes.get(1));
        assertInstanceOf(Shape.Outline.class, shapes.get(2));
        assertEquals("Treasure", waypoints.on("farming_1").getFirst().name());
        assertTrue(waypoints.savedOn("farming_1").isEmpty());
        settings.set(MARKER, false);
        noMarker();
        settings.set(MARKER, true);
        feet = new Vec3(38.5, 70.5, .5);
        game.ticks(30);
        assertEquals(4L, values.get(DISTANCE).orElseThrow());
        assertEquals(List.of("Treasure around here · Gorge cave"), lines);
        assertEquals(List.of(Map.of("place", "Gorge cave")), arrivals);
        assertEquals(1, waypoints.on("farming_1").size());
        now = now.plusSeconds(60);
        game.ticks(10);
        empty();
    }

    @Test
    void aFirstVisitWithTheBundledPlaces() {
        play(null);
        game.ticks(40);
        empty();
        chat(CAVE);
        assertEquals("258 70 -492", values.get(TARGET).orElseThrow());
        assertEquals(1, waypoints.on("farming_1").size());
        assertTrue(waypoints.savedOn("farming_1").isEmpty());
        assertTrue(lines.isEmpty());
        // On the desert above the cave, then in it.
        feet = new Vec3(258.5, 100, -491.5);
        game.ticks(10);
        assertTrue(lines.isEmpty() && arrivals.isEmpty());
        feet = new Vec3(260, 70, -491.5);
        game.ticks(20);
        assertEquals(List.of("Treasure around here · Gorge cave"), lines);
        // Nothing found there: the marker does not stay.
        now = now.plusSeconds(60);
        game.ticks(10);
        empty();
    }

    @Test
    void silentArrivalAndReplacement() throws IOException {
        start(true);
        settings.set(ARRIVE_LINE, false);
        chat(CAVE);
        feet = new Vec3(42, 70, 0);
        game.ticks(10);
        assertEquals(1, arrivals.size());
        assertTrue(lines.isEmpty());
        chat(BarnPatterns.HINT.examples().get(1));
        assertEquals("Desert ruins", values.get(PLACE).orElseThrow());
        assertEquals("320 102 -471", values.get(TARGET).orElseThrow());
        assertEquals(1, waypoints.on("farming_1").size());
        settings.set(TREASURE, false);
        chat(CAVE);
        empty();
    }

    @Test
    void foodChangesReminderHandInAndExpiry() throws IOException {
        start(false);
        chat(ASK);
        assertEquals(Map.of("food", "Steak", "carried", false, "reminder", false), wants.getFirst());
        String normal = hud(false);
        assertTrue(normal.contains("Hiker wants") && normal.contains("Steak") && normal.contains("not carried"), normal);
        stack = HikerFoodTest.stack("", "Steak");
        game.ticks(19);
        assertEquals(1, queries);
        game.ticks(1);
        assertEquals(2, queries);
        assertTrue(hud(false).contains("· carried"));
        chat("[NPC] Hungry Hiker: I asked for food that is from a cow.");
        assertEquals(Map.of("food", "Steak", "carried", true, "reminder", true), wants.getLast());
        chat(BarnPatterns.WANT.examples().get(2));
        assertEquals("Bread", values.get(FOOD).orElseThrow());
        assertFalse(values.get(CARRIED).orElseThrow());
        chat(ASK);
        stack = null;
        game.ticks(20);
        empty();
        chat(ASK);
        now = now.plusSeconds(600);
        game.ticks(20);
        empty();
        assertTrue(lines.isEmpty());
    }

    @Test
    void profileChangeClearsBothAndCancelsPendingArrival() throws IOException {
        start(true);
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        chat(CAVE);
        chat(ASK);
        assertTrue(values.get(BarnCard.KEY).isPresent());
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        feet = new Vec3(42, 70, 0);
        game.ticks(40);
        empty();
        assertTrue(arrivals.isEmpty() && lines.isEmpty());
        assertEquals(1, queries);
    }

    @Test
    void aTripForTheFoodKeepsBothUntilTheyExpire() throws IOException {
        start(true);
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1A", "farming_1", "Apple", id);
        chat(CAVE);
        chat(ASK);
        game.warp("mini2B", "hub", "Apple", id);
        empty();
        now = now.plusSeconds(300);
        game.warp("mini3C", "farming_1", "Apple", id);
        assertEquals("42 70 0", values.get(TARGET).orElseThrow());
        assertTrue(hud(false).contains("Steak"), hud(false));
        assertEquals(1, hints.size());
        assertEquals(1, wants.size());
        // The ten minutes run on while away.
        game.warp("mini2B", "hub", "Apple", id);
        now = now.plusSeconds(301);
        game.warp("mini3C", "farming_1", "Apple", id);
        assertTrue(values.get(FOOD).isEmpty());
        assertEquals("Gorge cave", values.get(PLACE).orElseThrow());
        // Another profile was asked nothing.
        game.warp("mini3C", "farming_1", "Pear", "00000000-0000-0000-0000-000000000002");
        empty();
        assertTrue(lines.isEmpty());
    }

    @Test
    void travelSwitchesAndDisable() throws IOException {
        start(true);
        chat(CAVE);
        chat(ASK);
        location("mini2B", "hub");
        chat(CAVE);
        chat(ASK);
        empty();
        location("mini3C", "farming_1");
        game.ticks(40);
        // The food is bought elsewhere: what the two asked is still there, and not told again.
        assertEquals("Gorge cave", values.get(PLACE).orElseThrow());
        assertEquals("Steak", values.get(FOOD).orElseThrow());
        assertEquals(1, waypoints.on("farming_1").size());
        assertEquals(1, hints.size());
        assertEquals(1, wants.size());
        chat(CAVE);
        chat(ASK);
        settings.set(CARD, false);
        assertTrue(values.get(BarnCard.KEY).isEmpty());
        settings.set(CARD, true);
        assertTrue(values.get(BarnCard.KEY).isPresent());
        settings.set(HIKER, false);
        assertTrue(values.get(FOOD).isEmpty());
        int before = queries;
        chat(ASK);
        game.ticks(40);
        assertEquals(before, queries);
        settings.set(HIKER, true);
        chat(ASK);
        settings.set(Setting.toggle("world.barn_clues.enabled", true), false);
        game.kernel().features().refresh();
        chat(CAVE);
        chat(ASK);
        game.ticks(40);
        empty();
        assertTrue(lines.isEmpty());
    }

    private void open(String block, double x, double y, double z) {
        game.kernel().events().post(new BlockUsed(block, new Vec3(x, y, z), 0));
    }

    @Test
    void openingTheChestEndsTheHunt() throws IOException {
        start(true);
        open("minecraft:chest", 42, 70, 0);
        chat(CAVE);
        open("minecraft:chest", 60, 70, 0);
        open("minecraft:stone", 42, 70, 0);
        assertEquals("Gorge cave", values.get(PLACE).orElseThrow());
        open("minecraft:chest", 42, 71, 1);
        empty();
        location("mini2B", "farming_1");
        empty();
    }
}
