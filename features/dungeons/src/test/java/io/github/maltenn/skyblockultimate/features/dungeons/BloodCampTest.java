package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BloodCamp.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class BloodCampTest {
    private static final String HISTORY = "2000,3000,6,4,8000,12000,12";
    private static final String OPEN = "Ah, we meet again...";
    private static final String MOVE = "Let's see how you can handle this.";
    private static final String DONE = "You have proven yourself. You may pass.";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private long now;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var id = Id.of("dungeons.blood");
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(id)).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        tracker = game.services().trackers().tracker(id);
        sidebar(20);
    }

    private void sidebar(int elapsed) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F5)"), GameText.of("Time Elapsed: " + elapsed + "s"))));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().contains("title Blood spawned"));
        assertFalse(game.alerts().contains("title Blood done"));
    }

    private void watcher(String line) {
        game.accept(new Facts.Chat(GameText.of("[BOSS] The Watcher: " + line), false));
    }

    private List<Map<String, Object>> listen(String trigger) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.blood_" + trigger), events::add);
        return events;
    }

    private void network(long ticks) {
        long at = now + 500000;
        game.accept(new Facts.Network(at, 1000, null, null, null, null, null, ticks, at, List.of(), null, 0));
    }

    private SeenEntity head(int id, int x) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:fixture", x, 64, 0, .5, 1, "fixture", 10L);
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void halfSpeedAndOneLocalCall() {
        tracker.setLabel("F5.history", HISTORY);
        var moves = listen("move");
        var kills = listen("kill_now");
        var clears = listen("cleared");
        assertFalse(game.session().mobs().wanted());
        watcher(OPEN);
        assertTrue(game.session().mobs().wanted());
        watcher("Go, fight!");
        for (int i = 0; i <= 4; i++) {
            now = i * 1000L;
            network(500 + i * 10);
        }
        watcher(MOVE);
        assertEquals(2L, values.get(SUMMONS).orElseThrow());
        assertEquals(2.0, values.get(MOVE_DELAY).orElseThrow());
        assertEquals(2.0, values.get(LAG).orElseThrow());
        assertEquals(3.0, values.get(KILL_IN).orElseThrow());
        assertEquals("learned", moves.getFirst().get("source"));
        assertEquals("server", moves.getFirst().get("timing"));
        scan(head(1, 1), head(2, 3));
        assertTrue(shapes().isEmpty());
        now += 200;
        scan(head(1, 2), head(2, 3));
        assertEquals(3, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertEquals(7, outline.box().center().x());
        assertFalse(assertInstanceOf(Shape.Line.class, shapes().get(1)).throughWalls());
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals("2.8s", label.text());
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(MARKS, true);
        settings.set(COLOR_STOP, "123456");
        assertEquals(0xff123456, ((Shape.Outline) shapes().getFirst()).argb());
        now = 6749;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        now++;
        game.ticks(2);
        assertEquals(1, kills.size());
        now = 7100;
        game.ticks(10);
        assertEquals(1, kills.size());
        assertEquals(1, game.alerts().stream().filter("title Kill Blood"::equals).count());
        assertTrue(values.get(KILL_IN).isEmpty());
        scan(new SeenEntity(10, SeenEntity.NAME_TAG, "[Lv90] Zombie 10/20❤", 1, 66, 0, .5, 1),
                new SeenEntity(11, SeenEntity.NAME_TAG, "[Lv90] The Watcher 10/20❤", 6, 66, 0, .5, 1));
        assertTrue(shapes().isEmpty());
        watcher("That will be enough for now.");
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals("spawned", values.get(PHASE).orElseThrow());
        watcher(DONE);
        watcher(DONE);
        assertEquals(1, clears.size());
        assertEquals(100L, clears.getFirst().get("predicted_error"));
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(CARD).isPresent());
        now += 5000;
        network(600);
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void learnsOnClearAndResetsOnlyNamedFloor() {
        var events = listen("move");
        watcher(OPEN);
        now = 2000;
        watcher(MOVE);
        assertEquals("client", events.getFirst().get("timing"));
        assertEquals("default", events.getFirst().get("source"));
        assertEquals("Kill in about 19s", values.get(CARD).orElseThrow().chip());
        assertNotNull(values.get(CARD).orElseThrow().render());
        scan(head(1, 1));
        now = 2400;
        scan(head(1, 4));
        now = 3000;
        scan();
        watcher(DONE);
        assertTrue(game.alerts().isEmpty());
        sidebar(1);
        watcher(OPEN);
        now += 2000;
        watcher(MOVE);
        assertEquals(1.0, values.get(KILL_IN).orElseThrow(), "the measured room replaces the starting value");
        assertEquals("learned", events.getLast().get("source"));
        assertEquals("Kill in 1.0s", values.get(CARD).orElseThrow().chip());
        tracker.setLabel("M5.history", HISTORY);
        settings.set(RESET_FLOOR, "F5");
        assertEquals("", settings.get(RESET_FLOOR));
        assertTrue(tracker.label("F5.history").isEmpty());
        assertEquals(HISTORY, tracker.label("M5.history").orElseThrow());
        assertTrue(values.get(KILL_IN).isEmpty());
    }

    @Test
    void theFirstRoomOfAProfileUsesStartingValues() {
        var kills = listen("kill_now");
        chat("The BLOOD DOOR has been opened!");
        assertEquals("Time not known yet", values.get(CARD).orElseThrow().chip(), "nothing to count from yet");
        now = 1000;
        watcher(OPEN);
        assertEquals(20.5, values.get(KILL_IN).orElseThrow());
        scan(head(1, 1));
        now += 200;
        scan(head(1, 2));
        assertEquals(17.1, ((Shape.Outline) shapes().getFirst()).box().center().x(), 1e-9);
        assertEquals("~3.9s", ((Shape.Label) shapes().getLast()).text());
        now += 3900;
        scan(head(1, 14));
        assertEquals("Now", ((Shape.Label) shapes().getLast()).text());
        now = 18000;
        watcher(MOVE);
        scan();
        now += 200;
        scan(head(2, 1));
        now += 200;
        scan(head(2, 2));
        assertEquals(12.9, ((Shape.Outline) shapes().getFirst()).box().center().x(), 1e-9);
        assertEquals("~1.9s", ((Shape.Label) shapes().getLast()).text());
        now = 21240;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        now = 21260;
        game.ticks(2);
        assertEquals("default", kills.getFirst().get("source"));
        now = 30000;
        game.ticks(4);
        assertEquals(1, kills.size());
        assertEquals("Now", values.get(CARD).orElseThrow().chip());
        assertEquals(List.of("title Kill Blood"), game.alerts());
    }

    @Test
    void theStartingValueWaitsForASlowServer() {
        for (int i = 0; i <= 10; i++) {
            now = i * 1000L;
            if (i == 2) watcher(OPEN);
            network(500 + i * 10);
        }
        // Ten ticks a second: 80 of 410 passed in eight seconds.
        assertEquals(16.5, values.get(KILL_IN).orElseThrow(), 1.1);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test
    void failureAndReadOnlyMode() {
        watcher(OPEN);
        watcher(MOVE);
        watcher("You have failed to prove yourself, and have paid with your lives.");
        watcher(DONE);
        assertEquals("failed", values.get(PHASE).orElseThrow());
        assertTrue(tracker.label("F5.history").isEmpty());
        assertFalse(game.session().mobs().wanted());
        sidebar(0);
        settings.set(LEARN, false);
        watcher(OPEN);
        watcher(DONE);
        assertTrue(tracker.label("F5.history").isEmpty());
    }

    @Test
    void deactivationDropsEverything() {
        tracker.setLabel("F5.history", HISTORY);
        watcher(OPEN);
        scan(head(1, 1));
        scan(head(1, 2));
        assertFalse(shapes().isEmpty());
        game.accept(new Facts.Location("m3", "SKYBLOCK", null, "hub", null));
        watcher(OPEN);
        assertTrue(values.get(PHASE).isEmpty());
        assertTrue(shapes().isEmpty());
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        settings.set(Setting.toggle("dungeons.blood.enabled", true), false);
        game.kernel().features().refresh();
        watcher(OPEN);
        assertTrue(values.get(PHASE).isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
    }
}
