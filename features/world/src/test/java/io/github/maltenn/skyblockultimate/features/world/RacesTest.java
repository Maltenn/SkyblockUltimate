package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.Races.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RacesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Waypoints points;
    private Vec3 feet = new Vec3(.5, 70, .5);
    private long now;
    private int queries;
    private boolean cancel;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> finishes = new ArrayList<>(), learned = new ArrayList<>(),
            ended = new ArrayList<>(), done = new ArrayList<>(), started = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var feature = module.features().stream().filter(f -> f.id().equals(Id.of("world.races")))
                .findFirst().orElseThrow();
        assertTrue(feature.enabledByDefault());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(feature)));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setInventory(match -> {
            queries++;
            return cancel && match.test(HikerFoodTest.stack("CANCEL_RACE_ITEM", "Cancel"));
        });
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        points = game.kernel().services().get(Waypoints.class);
        var triggers = game.services().triggers();
        triggers.listen(STARTED, started::add);
        triggers.listen(FINISHED, finishes::add);
        triggers.listen(LEARNED, learned::add);
        triggers.listen(ENDED, ended::add);
        triggers.listen(DONE, done::add);
        values.observe(Id.of("sbu.alert.line"), value -> value.ifPresent(s -> lines.add(s.toString())));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon_hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void area(String text) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + text))));
    }

    private void lift() { game.accept(new Facts.Chat(GameText.of(RacePatterns.LOCKED.examples().getFirst()), false)); }

    private void bar(int seconds) {
        game.accept(new Facts.Chat(GameText.of("PRECURSOR RUINS RACE 00:" + (seconds < 10 ? "0" : "")
                + seconds + ".000"), true));
    }

    private void end() {
        for (int i = 0; i < 3; i++) game.accept(new Facts.Chat(GameText.of("other"), true));
    }

    private RaceCard card() { return values.get(RaceCard.KEY).orElseThrow(); }

    private void quiet() {
        assertTrue(values.get(RaceCard.KEY).isEmpty());
        assertTrue(values.get(NAME).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void move(int x, int seconds) {
        feet = new Vec3(x + .5, 70, .5);
        now += 1000L * seconds;
        game.ticks(5);
    }

    private void walk(int step) {
        for (int i = 1; i <= 5; i++) {
            move(i * 8, step);
            bar(i * step);
        }
        end();
    }

    @Test
    void learnsThenGuidesAndCompares() {
        quiet();
        bar(0);
        assertEquals("Precursor Ruins", card().name());
        assertTrue(card().recording());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        walk(3);
        assertEquals(15000L, finishes.getFirst().get("millis"));
        assertEquals(1, lines.size());
        assertEquals(1, learned.size());
        assertEquals("Race Precursor Ruins 6", points.savedOn("dungeon_hub").getLast().name());
        game.ticks(101);
        quiet();
        move(0, 1);
        bar(0);
        assertEquals(6L, values.get(STOPS).orElseThrow());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "race".equals(group.category())));
        game.ticks(2);
        move(8, 2);
        bar(2);
        assertEquals(-1000L, card().delta());
        for (int i = 2; i <= 5; i++) {
            move(8 * i, 2);
            bar(i * 2);
        }
        end();
        assertEquals(2, learned.size());
        assertEquals(10000L, card().best());
        assertEquals(-5000L, card().delta(), "the finish shows the time against the old best");
        move(0, 1);
        bar(0);
        walk(3);
        assertEquals(2, learned.size());
        assertEquals(5000L, finishes.getLast().get("delta"));
        assertEquals(5000L, card().delta());
        settings.set(RECORD, "next_run");
        move(0, 1);
        bar(0);
        walk(4);
        assertEquals("record", learned.getLast().get("how"));
        assertEquals("off", settings.get(RECORD));
        assertEquals(10000L, card().best());
    }

    private void imported() {
        points.put("dungeon_hub", new Waypoint("Race Precursor Ruins 1", 0, 70, 0, -1));
        points.put("dungeon_hub", new Waypoint("Race Precursor Ruins 2", 40, 70, 0, -1));
    }

    @Test
    void continuousWalkAndRouteChangeKeepTimeButNotSplits() {
        bar(0);
        for (int i = 1; i <= 60; i++) {
            feet = new Vec3(.5 + i * 40.0 / 60, 70, .5);
            now += 250;
            if (i % 4 == 0) bar(i / 4);
            game.ticks(5);
        }
        end();
        assertTrue(card().splits() >= 6);
        points.put("dungeon_hub", new Waypoint("Race Precursor Ruins 2", 14, 70, 0, -1));
        bar(0);
        assertEquals(15000L, card().best());
        assertEquals(0, card().splits());
        assertEquals("imported", card().source());
    }

    @Test
    void differentNameEvenAtSameTimeStartsFresh() {
        bar(1);
        game.accept(new Facts.Chat(GameText.of("KING'S ROAD RACE 00:01.000"), true));
        assertEquals("King's Road", card().name());
        assertEquals(2, started.size());
        assertTrue(lines.isEmpty());
    }

    @Test
    void liveImportOverlayAndCancel() {
        bar(1);
        imported();
        assertEquals("imported", card().source());
        assertEquals(2, card().count());
        cancel = true;
        end();
        game.ticks(19);
        assertEquals(1, queries);
        bar(2);
        move(10, 2);
        bar(4);
        cancel = false;
        end();
        assertEquals(1, started.size());
        assertEquals(1, ended.size());
        assertTrue(lines.isEmpty() && learned.isEmpty());
        quiet();
    }

    @Test
    void overlayTimesOut() {
        cancel = true;
        bar(1);
        end();
        now += 10000;
        game.ticks(20);
        quiet();
        assertEquals(1, ended.size());
    }

    @Test
    void partialAndLobbyChangesStaySilent() {
        bar(40);
        assertEquals(true, started.getFirst().get("partial"));
        move(40, 10);
        bar(50);
        end();
        assertTrue(finishes.isEmpty() && learned.isEmpty());
        bar(1);
        assertTrue(values.get(BEST).isEmpty());
        location("hub");
        location("dungeon_hub");
        quiet();
        assertTrue(lines.isEmpty());
    }

    @Test
    void historyIsBoundedAndFolded() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("world_races"));
        var history = new RaceHistory(tracker);
        for (int i = 1; i <= 33; i++) history.save("Race " + i, new RaceBook.Best(i, 0, Map.of()));
        assertEquals(0, history.read("race 1", null).millis());
        assertEquals(2, history.read("race 2", null).millis());
        assertEquals(33, new RaceHistory(tracker).read("RACE 33", null).millis());
    }

    @Test
    void switchesClearOnlyLiveState() {
        imported();
        bar(1);
        settings.set(GUIDE, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(GUIDE, true);
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "race".equals(group.category())));
        settings.set(Setting.toggle("world.races.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
        assertEquals(2, points.savedOn("dungeon_hub").size());
        assertTrue(values.get(STOPS).isEmpty());
    }

    @Test
    void layersAndBottom() {
        area("Gunpowder Mines");
        lift();
        quiet();
        location("mining_2");
        area("Lapis Quarry");
        lift();
        quiet();
        area("Gunpowder Mines");
        quiet();
        lift();
        assertEquals(1, card().layer());
        area("Lapis Quarry");
        assertEquals(2, card().layer());
        assertEquals("Pigmen's Den", card().next());
        for (int i = 1; i <= 5; i++) move(i * 8, 3);
        area("Obsidian Sanctuary");
        assertEquals(15L, done.getFirst().get("seconds"));
        assertEquals(1, lines.size());
        assertEquals("Deep Caverns", learned.getFirst().get("race"));
        assertEquals(6, points.savedOn("deep_caverns").size());
        game.ticks(101);
        quiet();
        settings.set(DESCENT, "always");
        area("Gunpowder Mines");
        assertEquals(6, card().count());
        area("Slimehill");
        area("Gunpowder Mines");
        quiet();
        settings.set(DESCENT, "off");
        lift();
        quiet();
    }

    private void menu(String item) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Lift"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(7, "minecraft:paper", null, 1,
                GameText.of(item), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void waitForContentsAndCheckAnySlot() {
        location("mining_2");
        area("Gunpowder Mines");
        menu("Obsidian Sanctuary");
        quiet();
        menu("Lapis Quarry");
        assertEquals(1, card().layer());
        now += 1800000;
        game.ticks(5);
        quiet();
        assertTrue(lines.isEmpty());
    }

    @Test
    void attemptsAndLearnedRouteSurviveAWarp() {
        bar(0);
        walk(2);
        assertEquals(1, learned.size());
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.warp("mini3C", "dungeon_hub", "Apple", "00000000-0000-0000-0000-000000000001");
        feet = new Vec3(.5, 70, .5);
        bar(0);
        assertEquals(2, card().runs());
        assertEquals("learned", card().source());
    }
}
