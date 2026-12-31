package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.PestFinder.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PestFinderTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 100_000;
    private int watches;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(PestFinder.MARK, "name");
        game.services().setParticles(new Particles() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> types) {
                assertEquals(Set.of(TRAIL_PARTICLE), types);
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, island, null));
    }

    private void tab(int alive, String plots) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of("               Info", "Area: Garden", " Server: mini70CE", "Pests:",
                        " Alive: " + alive, " Plots: " + plots, " Spray: None").stream().map(GameText::of).toList()));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("8:50am"), GameText.of(name))));
    }

    private void move(double x, Facts.SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", x, 68, 0, List.of(tags)));
        waitFor(250);
    }

    private void waitFor(long millis) {
        now += millis;
        game.ticks(5);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private List<Map<String, Object>> listen(String key) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("garden." + key), events::add);
        return events;
    }

    private static SkyblockItem vacuum() {
        return new SkyblockItem("SKYMART_VACUUM", Optional.empty(), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void routeAndTransitions() {
        var added = listen("pest_plot_infested");
        var removed = listen("pest_plot_cleared");
        var clear = listen("pests_clear");
        assertFalse(game.session().mobs().wanted());
        tab(4, "3, 11");
        assertTrue(game.session().mobs().wanted());
        area("Plot - 3  x1");
        move(96);
        assertEquals("3", values.get(PLOT).orElseThrow());
        assertEquals(1L, values.get(PLOT_PESTS).orElseThrow());
        assertEquals("11", values.get(NEXT_PLOT).orElseThrow());
        assertEquals(48L, values.get(NEXT_DISTANCE).orElseThrow());
        assertEquals(3L, values.get(NEXT_COUNT).orElseThrow());
        assertTrue(values.get(NEXT_EXACT).orElseThrow());
        assertEquals(3, shapes().size());
        assertTrue(shapes().contains(new Shape.Beam(new Vec3(192, 66, 0), 0xffff5555)));
        SafeMarks.check(game, 0xFF5555, Tone.DANGER);
        assertFalse(((Shape.Outline) shapes().getFirst()).throughWalls());
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows a pest through walls");
        settings.set(HIDE_CURRENT, false);
        settings.set(THROUGH_WALLS, true);
        waitFor(250);
        assertEquals(6, shapes().size());
        assertTrue(((Shape.Outline) shapes().getFirst()).throughWalls());
        settings.set(MAX_MARKERS, 1L);
        waitFor(250);
        assertEquals(3, shapes().size());
        area("The Garden  x4");
        move(0);
        assertEquals("3", values.get(NEXT_PLOT).orElseThrow());
        assertTrue(values.get(PLOT).isEmpty());
        assertEquals(2, added.size());
        tab(2, "11");
        assertEquals(List.of(Map.of("plot", "3")), removed);
        settings.set(CLEAR_TITLE, true);
        tab(0, "");
        tab(0, "");
        assertEquals(2, removed.size());
        assertEquals(List.of(Map.of("plots_cleared", 2L)), clear);
        // Turned on by name, so it shows though small notices are off.
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).orElseThrow().toString().contains("Garden clear"));
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(INFESTED).isEmpty());
        assertTrue(shapes().isEmpty());
        assertEquals("confirmed", values.get(LAYOUT).orElseThrow());
    }

    private static Facts.SeenEntity tag(int id, String species, double x) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, "[Lv1] " + species + " 10❤",
                x, 68, 0, 0.5, 1.975);
    }

    @Test
    void repeatedNamesUseLiveDistancesAndRespectTheKillSwitch() {
        tab(2, "3, 11");
        move(96, tag(1, "Fly", 100));
        assertEquals(4.0, values.get(NEAREST).orElseThrow());
        move(96, tag(1, "Fly", 102));
        assertEquals(6.0, values.get(NEAREST).orElseThrow());
        try {
            TextPattern.applyRemote(Map.of(), GardenPatterns.PEST.key()::equals);
            waitFor(250);
            assertEquals(0L, values.get(VISIBLE).orElseThrow());
            assertTrue(values.get(NEAREST).isEmpty());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        waitFor(250);
        assertEquals(1L, values.get(VISIBLE).orElseThrow());
    }

    @Test
    void visiblePestsAndHud() {
        tab(6, "3, 11");
        assertTrue(GardenHud.content(values).toString().contains("Pests in plots"));
        move(47.9, tag(1, "Fly", 50), tag(2, "Field Mouse", 51), tag(3, "Zombie", 52));
        assertEquals(2L, values.get(VISIBLE).orElseThrow());
        assertEquals(2.1, values.get(NEAREST).orElseThrow());
        assertEquals(10, shapes().size());
        assertFalse(values.get(NEXT_EXACT).orElseThrow());
        assertTrue(GardenHud.content(values).toString().contains("plot 3, here"));
        settings.set(THROUGH_WALLS, true);
        settings.set(LINE, true);
        move(96, tag(1, "fLy", 100));
        assertEquals(6, shapes().size());
        assertFalse(((Shape.Outline) shapes().get(4)).throughWalls());
        assertFalse(((Shape.Label) shapes().get(5)).throughWalls());
        assertFalse(((Shape.Line) shapes().get(3)).throughWalls());
        assertEquals("11", values.get(NEXT_PLOT).orElseThrow());
        move(190);
        assertEquals("3", values.get(NEXT_PLOT).orElseThrow());
    }

    private void particle(double x) {
        game.kernel().events().post(new ParticleSeen(TRAIL_PARTICLE, new Vec3(x, 68, 0), now));
    }

    @Test
    void vacuumGatingGuessAndExpiry() {
        var guesses = listen("pest_guess");
        settings.set(SHOW_WHEN, "vacuum");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        tab(1, "3");
        move(0);
        assertTrue(shapes().isEmpty());
        assertEquals(0, watches);
        held.set(vacuum());
        assertEquals(1, watches);
        waitFor(250);
        assertEquals(3, shapes().size());
        particle(2);
        particle(5);
        waitFor(400);
        assertEquals(1, guesses.size());
        assertEquals("3", values.get(GUESS_PLOT).orElseThrow());
        assertEquals("plot", values.get(GUESS_KIND).orElseThrow());
        assertEquals(96L, values.get(GUESS_DISTANCE).orElseThrow());
        assertTrue(GardenHud.content(values).toString().contains("Plot 3 · 96 m"));
        assertEquals(6, shapes().size());
        assertFalse(((Shape.Outline) shapes().get(4)).throughWalls());
        assertFalse(((Shape.Label) shapes().get(5)).throughWalls());
        held.clear();
        assertEquals(0, watches);
        waitFor(9_999);
        assertEquals(6, shapes().size());
        waitFor(1);
        assertEquals(3, shapes().size());
        waitFor(10_000);
        assertTrue(values.get(GUESS_KIND).isEmpty());
        assertTrue(shapes().isEmpty());
        held.set(vacuum());
        location("hub");
        assertEquals(0, watches);
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(NEXT_PLOT).isEmpty());
    }

    @Test
    void spotEndsOnApproachNewTrailOrClearAndWorldResetDropsDemand() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(vacuum());
        assertEquals(0, watches);
        tab(3, "3, 11");
        move(80);
        for (int i = 1; i <= 4; i++) particle(80 + i * 3);
        held.clear();
        waitFor(400);
        assertEquals("spot", values.get(GUESS_KIND).orElseThrow());
        move(88);
        assertTrue(values.get(GUESS_KIND).isEmpty());
        held.set(vacuum());
        move(0);
        particle(2);
        particle(5);
        waitFor(400);
        assertEquals("3", values.get(GUESS_PLOT).orElseThrow());
        particle(2);
        assertTrue(values.get(GUESS_PLOT).isEmpty());
        particle(5);
        waitFor(400);
        tab(2, "11");
        assertTrue(values.get(GUESS_PLOT).isEmpty());
        game.accept(new Facts.Location("mini71CE", "SKYBLOCK", null, "garden", null));
        assertEquals(0, watches);
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        tab(1, "11");
        assertEquals(1, watches);
    }

    @Test
    void layoutSurvivesGardenVisitsAndTiesPreferMorePests() {
        tab(5, "1, 3");
        area("Plot - Beans  x3");
        move(96);
        assertEquals("corrected", values.get(LAYOUT).orElseThrow());
        assertEquals("1", values.get(NEXT_PLOT).orElseThrow());
        location("hub");
        location("garden");
        assertEquals("corrected", values.get(LAYOUT).orElseThrow());
        tab(5, "1, 3");
        area("The Garden  x5");
        move(0, tag(1, "Rat", 49), tag(2, "Fly", 50));
        assertEquals("3", values.get(NEXT_PLOT).orElseThrow());
        assertEquals(2L, values.get(NEXT_COUNT).orElseThrow());
    }

    @Test
    void recordedMenuAliasesAndProfileReset() {
        tab(5, "5, 13, 3");
        move(-45);
        boolean found = false;
        for (var timed : recording("menus.jsonl.gz").facts()) {
            if (timed.fact() instanceof Facts.MenuOpened open) {
                found = CONFIGURE.compiled().matcher(open.title().plain()).matches();
                if (found) game.accept(open);
            } else if (found && timed.fact() instanceof Facts.MenuContents contents) {
                game.accept(contents);
                if (values.get(LAYOUT).orElseThrow().equals("corrected")) break;
            }
        }
        assertTrue(found);
        waitFor(250);
        assertEquals("corrected", values.get(LAYOUT).orElseThrow());
        assertEquals("5", values.get(NEXT_PLOT).orElseThrow());
        assertEquals(2L, values.get(NEXT_COUNT).orElseThrow());
        assertTrue(values.get(NEXT_EXACT).orElseThrow());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Plot 13 · 1 pest")));
        waitFor(60_000);
        assertFalse(values.get(NEXT_EXACT).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789abc"), false));
        assertEquals("table", values.get(LAYOUT).orElseThrow());
    }

    @Test
    void correctedGridComesBackAfterAWarp() {
        String id = "12345678-1234-1234-1234-123456789abc";
        game.warp("mini70CE", "garden", "Apple", id);
        boolean found = false;
        for (var timed : recording("menus.jsonl.gz").facts()) {
            if (timed.fact() instanceof Facts.MenuOpened open) {
                found = CONFIGURE.compiled().matcher(open.title().plain()).matches();
                if (found) game.accept(open);
            } else if (found && timed.fact() instanceof Facts.MenuContents contents) {
                game.accept(contents);
                if (values.get(LAYOUT).orElseThrow().equals("corrected")) break;
            }
        }
        assertEquals("corrected", values.get(LAYOUT).orElseThrow());
        game.warp("mini71CE", "garden", "Apple", id);
        assertEquals("corrected", values.get(LAYOUT).orElseThrow());
        game.warp("mini72CE", "garden", "Pear", id.replace('1', '2'));
        assertEquals("table", values.get(LAYOUT).orElseThrow());
    }

    @Test
    void anIdAfterTheTabListTellsNoPlotTwice() {
        String id = "12345678-1234-1234-1234-123456789abc";
        game.warp("mini70CE", "garden", "Apple", id);
        var infested = listen("pest_plot_infested");
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        tab(4, "3, 11");
        assertEquals(2, infested.size());
        area("Plot - 3  x1");
        move(96);
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false));
        waitFor(250);
        assertEquals(2, infested.size());
        assertEquals("3", values.get(PLOT).orElseThrow());
        assertEquals(1L, values.get(PLOT_PESTS).orElseThrow());
    }

    private static Recording recording(String suffix) {
        return Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-" + suffix));
    }

    @Test
    void recordedSidebarWording() {
        for (String file : List.of("guide-1.jsonl", "menus.jsonl.gz")) {
            String example = file.startsWith("guide") ? "Plot - 14  x1" : "The Garden  x8";
            assertTrue(recording(file).facts().stream().anyMatch(t -> t.fact() instanceof Facts.Scoreboard board
                    && board.lines().stream().map(line -> CleanText.clean(line.plain()).strip())
                    .anyMatch(line -> line.equals(example) && SIDEBAR.compiled().matcher(line).matches())));
        }
    }

    @Test
    void thePestOfYourContestStandsOut() {
        tab(2, "3");
        var pests = new Facts.SeenEntity[]{tag(1, "Moth", 97), tag(2, "Rat", 98)};
        move(96, pests);
        assertEquals(1, colors().size());
        try (var held = values.publish(SkyblockValues.HELD_ITEM)) {
            held.set(new SkyblockItem("SKYMART_VACUUM", Optional.empty(), "", List.of("Now Playing: Wings of Harmony (Moth)"),
                    1, Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                    Optional.empty(), Map.of()));
            assertEquals("Moth", values.get(GardenStereo.PEST).orElseThrow());
            move(95, pests);
            assertEquals(Set.of(0xffffaa00, 0xff55ff55), colors());
        }
    }

    private Set<Integer> colors() {
        Set<Integer> found = new java.util.HashSet<>();
        for (Shape shape : shapes()) if (shape instanceof Shape.Label label && !label.text().contains("Plot")) found.add(label.argb());
        return found;
    }
}
