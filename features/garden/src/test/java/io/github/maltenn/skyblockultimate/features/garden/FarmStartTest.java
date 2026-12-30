package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmStart.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FarmStartTest {
    private ReplayHarness game;
    private Subscription scan;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private long now = 100_000;
    private final List<Map<String, Object>> ends = new ArrayList<>();
    private final List<Map<String, Object>> starts = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(FarmStart.MARK, "both");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(ContestWatch.REMIND, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        settings.set(PlotBorders.BORDERS, "off");
        scan = game.session().mobs().need();
        held = values.publish(SkyblockValues.HELD_ITEM);
        wheat();
        game.services().triggers().listen(Id.of("garden.farm_run_start"), starts::add);
        game.services().triggers().listen(Id.of("garden.farm_run_end"), ends::add);
        move(0, -96);
    }

    @Test
    void theContestDoesNotSendYouToYourCurrentPlot() {
        profile(1);
        settings.set(PIN_START, true);
        assertEquals("pinned", values.get(STATE).orElseThrow());
        settings.set(ContestWatch.WANTED, "Wheat");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden",
                "Jacob's Contest:", " Starts In: 2m", " ○ Wheat", " ○ Potato", " ○ Pumpkin")
                .stream().map(GameText::of).toList()));
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin"), game.alerts().toString());
    }

    private void wheat() { held.set(ToolCheckTest.tool("THEORETICAL_HOE_WHEAT", 100)); }

    private void island(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
        game.ticks(4);
    }

    private void move(int x, int z) {
        game.accept(new Facts.Entities("Me", x, 68, z, List.of()));
        game.ticks(4);
    }

    private void farm(String block, int x, int z, int count) {
        for (int i = 0; i < count; i++) {
            now += 50;
            game.kernel().events().post(new BlockBroken("minecraft:" + block, new Vec3(x, 69, z), now));
        }
    }

    private void gap() {
        now += 6000;
        game.ticks(4);
    }

    private int shapes() { return game.services().worldShapes().shapes().size(); }

    @AfterEach
    void healthy() {
        scan.close();
        assertEquals(List.of(), game.errors());
    }

    @Test
    void gapAndDisplaySettings() {
        profile(1);
        farm("wheat", 1, -96, 30);
        game.ticks(4);
        assertEquals(0, shapes());
        assertEquals("farming", values.get(STATE).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        gap();
        assertEquals(0, shapes());
        assertTrue(FarmStartCard.content(values).toString().contains("At start"));
        move(15, -96);
        assertEquals(5, shapes());
        assertEquals(1, ends.size());
        assertEquals("gap", ends.getFirst().get("reason"));
        assertEquals(1L, values.get(RUNS_SESSION).orElseThrow());
        assertEquals(30L, values.get(STOP_BLOCKS).orElseThrow());
        assertEquals(15L, values.get(DISTANCE).orElseThrow());
        assertEquals(15L, values.get(STOP_DISTANCE).orElseThrow());
        assertEquals(6L, values.get(STOP_AGE).orElseThrow());
        String card = FarmStartCard.content(values).toString();
        for (String text : List.of("Wheat", "Last stop", "15 m", "6s ago", "30 blocks")) {
            assertTrue(card.contains(text), card);
        }
        settings.set(BEAM, false);
        assertEquals(4, shapes());
        settings.set(MARK, "name");
        for (var shape : game.services().worldShapes().shapes()) {
            if (shape instanceof Shape.Label label) assertFalse(label.throughWalls());
            if (shape instanceof Shape.Outline outline) assertFalse(outline.throughWalls());
        }
        settings.set(SHOW, "start");
        assertTrue(values.get(STOP_PLOT).isEmpty());
        assertEquals(2, shapes());
        settings.set(SHOW, "last_stop");
        assertTrue(values.get(PLOT).isEmpty());
        assertEquals(2, shapes());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(NEAR_BLOCKS, 16L);
        assertEquals(0, shapes());
        settings.reset(NEAR_BLOCKS);
        settings.set(Setting.toggle("garden.farm_start.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, shapes());
        for (var key : List.of(CROP, PLOT, DISTANCE, PINNED, STOP_PLOT, STOP_DISTANCE, STOP_BLOCKS,
                STOP_AGE, STATE, RUNS_SESSION, LOOK, CARD)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void teleportAndMultiplePlots() {
        profile(1);
        farm("wheat", 1, -96, 30);
        move(40, -96);
        assertEquals("teleport", ends.getFirst().get("reason"));
        assertEquals(5, shapes());
        move(96, 0);
        farm("wheat", 96, 0, 30);
        gap();
        move(0, 0);
        assertEquals("Plot 3", values.get(STOP_PLOT).orElseThrow());
        assertEquals("Plot 3", values.get(PLOT).orElseThrow());
        settings.set(ALL_PLOTS, true);
        assertEquals(7, shapes());
        move(96, 0);
        assertEquals("Plot 1", values.get(STOP_PLOT).orElseThrow());
    }

    @Test
    void filtersAndMoonflower() {
        farm("wheat", 1, -96, 30);
        profile(1);
        farm("melon", 1, -96, 30);
        farm("wheat", 0, 0, 30);
        held.set(ToolCheckTest.tool("GENERIC", 10));
        farm("wheat", 1, -96, 30);
        assertTrue(starts.isEmpty());
        held.set(ToolCheckTest.tool("THEORETICAL_HOE_SUNFLOWER", 10));
        // Everything that reads the crop from the tool, as the test says it here.
        for (String id : List.of("farming", "milestone_alert", "sowdust")) {
            settings.set(Setting.toggle("garden." + id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        values.publish(FarmingRate.CROP).set("Moonflower");
        farm("sunflower", 1, -96, 30);
        gap();
        assertEquals("Moonflower", ends.getFirst().get("crop"));
    }

    @Test
    void resumeAndExpiry() {
        profile(1);
        settings.set(MIN_BLOCKS, 5L);
        farm("wheat", 1, -96, 5);
        gap();
        move(3, -96);
        assertTrue(values.get(STOP_PLOT).isEmpty());
        farm("wheat", 3, -96, 5);
        assertEquals(true, starts.getLast().get("resumed"));
        assertEquals(true, starts.getLast().get("at_start"));
        move(11, -96);
        farm("wheat", 11, -96, 1);
        gap();
        move(0, -96);
        assertEquals(11L, values.get(STOP_DISTANCE).orElseThrow());
        settings.set(KEEP_HOURS, 1L);
        now += 3_600_000;
        game.ticks(4);
        assertTrue(values.get(STOP_PLOT).isEmpty());
        assertTrue(values.get(PLOT).isPresent());
    }

    @Test
    void switchesAndReset() {
        profile(1);
        settings.set(PIN_START, true);
        assertFalse(settings.get(PIN_START));
        assertEquals("pinned", values.get(STATE).orElseThrow());
        move(15, -96);
        assertTrue(values.get(PINNED).orElseThrow());
        settings.set(UNPIN, true);
        assertFalse(settings.get(UNPIN));
        assertEquals(0, shapes());
        var reset = Id.of("garden.farm_start_reset");
        for (boolean all : List.of(false, true)) {
            move(0, -96);
            farm("wheat", 1, -96, 30);
            gap();
            move(15, -96);
            game.services().triggers().fire(reset, Map.of("crop", "Melon"));
            assertEquals(5, shapes());
            game.services().triggers().fire(reset, all ? Map.of() : Map.of("crop", "Wheat"));
            assertEquals(2, shapes());
        }
        settings.set(FORGET, true);
        assertFalse(settings.get(FORGET));
        assertEquals(0, shapes());
        move(0, 0);
        settings.set(PIN_START, true);
        assertEquals("no_plot", values.get(STATE).orElseThrow());
        assertFalse(settings.get(PIN_START));
    }

    @Test
    void learnedStartMovesAndOffSavesTheLastRun() {
        profile(1);
        var moved = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.farm_start_moved"), moved::add);
        farm("wheat", 1, -96, 30);
        gap();
        move(20, -96);
        farm("wheat", 20, -96, 30);
        held.clear();
        gap();
        assertEquals("tool", ends.getLast().get("reason"));
        assertEquals(List.of(Map.of("crop", "Wheat", "plot", "1")), moved);
        wheat();
        farm("wheat", 20, -96, 30);
        var enabled = Setting.toggle("garden.farm_start.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals("off", ends.getLast().get("reason"));
        assertTrue(values.get(STATE).isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        move(0, -96);
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
        assertEquals(20L, values.get(STOP_DISTANCE).orElseThrow());
        assertEquals(3L, values.get(RUNS_SESSION).orElseThrow());
    }

    @Test
    void profilesAndWorlds() {
        profile(1);
        farm("wheat", 1, -96, 30);
        gap();
        move(20, -96);
        farm("wheat", 20, -96, 30);
        profile(2);
        assertEquals(0, shapes());
        assertEquals(1, ends.size());
        settings.set(PIN_START, true);
        profile(1);
        assertEquals(20L, values.get(STOP_DISTANCE).orElseThrow());
        profile(2);
        assertTrue(values.get(PINNED).orElseThrow());
        farm("wheat", 20, -96, 30);
        island("hub");
        assertEquals("world", ends.getLast().get("reason"));
        for (String mode : List.of("hub", "farming_1")) {
            island(mode);
            farm("wheat", 1, -96, 30);
            gap();
            assertEquals(0, shapes());
            assertTrue(values.get(STATE).isEmpty());
        }
        assertEquals(2, ends.size());
    }
}
