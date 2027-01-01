package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertFalse;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import static io.github.maltenn.skyblockultimate.features.garden.PlotBorders.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class PlotBordersTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Subscription scan;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(100_000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        // Replay has no platform feet provider. Supply the same snapshot as an active mob scan.
        scan = game.session().mobs().need();
    }

    @AfterEach
    void finish() {
        scan.close();
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, island, null));
    }

    private void move(double x, double z) {
        game.accept(new Facts.Entities("Me", x, 68, z, List.of()));
        game.ticks(4);
    }

    private List<Map<String, Object>> listen(String id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private void cleared() {
        for (var key : List.of(NAME, NUMBER, PRESET, EDGE, SIDE, ACROSS)) assertTrue(values.get(key).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void barnAndIslandScope() {
        settings.set(BORDERS, "edge");
        move(-96, 0);
        assertEquals(48L, values.get(EDGE).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        move(-53, 0);
        assertEquals("2", values.get(NAME).orElseThrow());
        assertEquals(2L, values.get(NUMBER).orElseThrow());
        assertEquals(5L, values.get(EDGE).orElseThrow());
        assertEquals("east", values.get(SIDE).orElseThrow());
        assertEquals("Barn", values.get(ACROSS).orElseThrow());
        assertEquals(3, game.services().worldShapes().shapes().size());
        SafeMarks.check(game, 0xFFAA00, Tone.WARNING);
        settings.set(BORDERS, "current");
        settings.set(BUILD_LIMIT, true);
        game.ticks(4);
        SafeMarks.check(game, 0xFF5555, Tone.DANGER, "Build limit");
        settings.set(BORDERS, "edge");
        settings.set(BUILD_LIMIT, false);
        move(-96, 0);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        move(0, 0);
        cleared();
        move(239, 0);
        assertTrue(values.get(ACROSS).isEmpty());
        move(241, 0);
        cleared();
        move(-53, 0);
        location("hub");
        cleared();
    }

    @Test
    void crossingRequiresOneBlockInside() {
        var events = listen("garden.plot_entered");
        move(-192, 0);
        for (double x : new double[]{-144.1, -143.9, -144.2, -143.2, -144.3}) move(x, 0);
        assertEquals(1, events.size());
        move(-143, 0);
        move(-100, 0);
        assertEquals(2, events.size());
        assertEquals(Map.of("plot", "2", "number", 2L, "from", "10"), events.getLast());
        move(0, 0);
        move(-96, 0);
        assertEquals("", events.getLast().get("from"));
    }

    @Test
    void approachWorksWithoutWalls() {
        settings.set(BORDERS, "off");
        var events = listen("garden.plot_edge");
        for (int x : new int[]{-96, -54, -52, -56, -54}) move(x, 0);
        assertEquals(List.of(Map.of("plot", "2", "side", "east", "blocks", 6L)), events);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        move(-57, 0);
        move(-54, 0);
        assertEquals(2, events.size());
        settings.set(BORDERS, "edge");
        game.ticks(4);
        assertEquals(3, game.services().worldShapes().shapes().size());
        assertEquals(2, events.size());
    }

    private void profile(int suffix) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + suffix), false));
        game.ticks(4);
    }

    @Test
    void recordedMenuPersistsPerProfile() {
        profile(1);
        move(-96, -96);
        var capture = PlotBookTest.capture();
        game.accept(capture.open());
        game.accept(capture.contents());
        game.ticks(4);
        assertEquals("CLEARED", values.get(NAME).orElseThrow());
        assertEquals(19L, values.get(UNLOCKED).orElseThrow());
        move(192, 0);
        assertEquals("Potato Farm", values.get(PRESET).orElseThrow());
        move(0, 0);
        cleared();
        assertEquals(19L, values.get(UNLOCKED).orElseThrow());
        game.services().flush();
        finish();
        start();
        profile(1);
        move(-96, -96);
        assertEquals("CLEARED", values.get(NAME).orElseThrow());
        assertEquals(19L, values.get(UNLOCKED).orElseThrow());
        profile(2);
        assertEquals("5", values.get(NAME).orElseThrow());
        assertTrue(values.get(UNLOCKED).isEmpty());
        profile(1);
        move(-53, -96);
        assertEquals("CLEARED", values.get(NAME).orElseThrow());
        settings.set(Setting.toggle("garden.plots.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        cleared();
        // The map, Fortune and the armor reminder still share the plot reading.
        assertEquals(19L, values.get(UNLOCKED).orElseThrow());
    }

    @Test
    void sidebarUpdatesWhileStationary() {
        move(-96, 0);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("8:50am"), GameText.of("Plot - Beans"))));
        game.ticks(4);
        assertEquals("Beans", values.get(NAME).orElseThrow());
        assertEquals(2L, values.get(NUMBER).orElseThrow());
    }

    private int press() {
        game.kernel().events().post(new FeatureKeyPressed(Id.of("garden.other")));
        game.kernel().events().post(new FeatureKeyPressed(Id.of("garden.plots")));
        game.ticks(4);
        return game.services().worldShapes().shapes().size();
    }

    @Test
    void keyShowsTheWholePlotAndSurvivesAWarp() {
        move(-96, 0);
        assertEquals(2, press()); // outline and build limit
        assertEquals("Plot borders: the plot I am on", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals("off", settings.get(BORDERS));
        location("hub");
        location("garden");
        move(-96, 0);
        assertEquals(2, game.services().worldShapes().shapes().size());
        assertEquals(0, press());
        settings.set(BORDERS, "all");
        assertEquals(0, press());
        settings.set(BORDERS, "current"); // choosing in the settings undoes the key
        game.ticks(4);
        assertEquals(2, game.services().worldShapes().shapes().size());
        assertEquals(0, press());
        press(); // leave the shared memory as it was
    }

    @Test
    void aSprayonatorOutlinesItsPlot() {
        move(-96, 0);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        try (var held = values.publish(SkyblockValues.HELD_ITEM)) {
            held.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"SPRAYONATOR\"}"), "Sprayonator", List.of(), 1).orElseThrow());
            game.ticks(4);
            assertFalse(game.services().worldShapes().shapes().isEmpty());
            location("hub");
            location("garden");
            move(-96, 0);
            assertFalse(game.services().worldShapes().shapes().isEmpty(), "still in hand after a warp");
            settings.set(SPRAYONATOR, false);
            game.ticks(4);
            assertTrue(game.services().worldShapes().shapes().isEmpty());
            settings.set(SPRAYONATOR, true);
            held.clear();
            game.ticks(4);
            assertTrue(game.services().worldShapes().shapes().isEmpty());
        }
    }

    private void sidebar(String title, String plot) {
        game.accept(new Facts.Scoreboard(GameText.of(title), List.of(GameText.of("8:50am"), GameText.of("Plot - " + plot))));
        game.ticks(4);
    }

    @Test
    void aVisitedGardenDoesNotRenameTheOwnPlots() {
        profile(1);
        move(-96, 0);
        sidebar("SKYBLOCK", "Beans");
        location("hub");
        location("garden");
        move(-96, 0);
        sidebar("SKYBLOCK GUEST", "Theirs");
        assertEquals("Beans", values.get(NAME).orElseThrow());
        location("hub");
        location("garden");
        move(-96, 0);
        assertEquals("Beans", values.get(NAME).orElseThrow());
    }
}
