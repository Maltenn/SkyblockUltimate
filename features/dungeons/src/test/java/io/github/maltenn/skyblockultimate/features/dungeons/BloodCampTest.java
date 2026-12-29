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
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BloodCampTest {
    private static final String HISTORY = "2000,3000,6,4,8000,12000,12,20,20;2000,3000,6,4,8000,12000,12,20,20";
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
        sidebar(elapsed, "m1DV");
    }

    private void sidebar(int elapsed, String server) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 " + server),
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
        now = 6749;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        now++;
        game.ticks(2);
        assertEquals(1, kills.size());
        now = 7100;
        game.ticks(10);
        assertEquals(1, kills.size());
        assertEquals("Kill now", values.get(CARD).orElseThrow().call());
        assertEquals(1, game.alerts().stream().filter("title Kill blood"::equals).count());
        assertTrue(values.get(KILL_IN).isEmpty());
        scan(tag(10, "[Lv90] Zombie 10/20❤", 1), tag(11, "[Lv90] The Watcher 10/20❤", 6));
        watcher("That will be enough for now.");
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals("spawned", values.get(PHASE).orElseThrow());
        assertEquals("Kill the rest · 1 left", values.get(CARD).orElseThrow().call());
        watcher(DONE);
        watcher(DONE);
        assertEquals(1, clears.size());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(CARD).isPresent());
        now += 5000;
        network(600);
        assertTrue(values.get(CARD).isEmpty());
    }

    /** His live tag has brackets and Hypixel's private-use icons, no level and no health. He is never a mob to kill. */
    @Test
    void theWatchersOwnTag() {
        for (String his : List.of("\uFD3E \uE07B The Watcher \uFD3F", "\uFD3E \uE07B\uE073 The Watcher \uFD3F",
                "\uFD3E \u2643 The Watcher \uFD3F")) {
            watcher(OPEN);
            scan(tag(10, "[Lv90] \uE07B Zombie 10/20\uE010", 1), tag(11, his, 6));
            watcher("That will be enough for now.");
            assertEquals(1L, values.get(LEFT).orElseThrow(), his);
        }
    }

    private SeenEntity tag(int id, String name, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, name, x, 66, 0, .5, 1);
    }

    @Test
    void marksOnTheStops() {
        watcher(OPEN);
        now = 18000;
        watcher(MOVE);
        scan(head(1, 1), head(2, 3));
        assertTrue(shapes().isEmpty(), "a head at rest is no mark");
        now += 200;
        scan(head(1, 2), head(2, 3));
        assertEquals(3, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertEquals(12.9, outline.box().center().x(), 1e-9);
        assertFalse(assertInstanceOf(Shape.Line.class, shapes().get(1)).throughWalls());
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals("1.7s ±0.5s", label.text());
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(MARKS, true);
        settings.set(COLOR_STOP, "123456");
        assertEquals(0xff123456, ((Shape.Outline) shapes().getFirst()).argb());
        now += 200;
        scan(head(1, 3), head(2, 4));
        assertEquals(6, shapes().size());
        var labels = shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
        assertTrue(labels.getFirst().startsWith("1 · 1.") && labels.getLast().startsWith("2 · 1."), labels.toString());
        assertEquals(2, values.get(CARD).orElseThrow().next().size());
        assertEquals(2L, values.get(SUMMONS).orElseThrow(), "one line, two heads");
        assertEquals(14L, values.get(CARD).orElseThrow().total());
        scan();
        assertTrue(shapes().isEmpty());
        now = 21000;
        game.ticks(4);
        assertTrue(game.alerts().isEmpty(), "he is at work again, so nothing to call: " + game.alerts());
    }

    /** He stands still, says his line at 18 s and sets off at {@code away}. */
    private void room(long away) {
        now += 60_000;
        long start = now;
        sidebar(1);
        watcher(OPEN);
        for (long at = 200; at <= away + 400; at += 200) {
            now = start + at;
            if (at == 18000) watcher(MOVE);
            scan(tag(11, "[Lv90] The Watcher 10/20❤", at <= away ? 0 : 4));
        }
        watcher(DONE);
    }

    @Test
    void learnsWhenHeSetsOffAndResetsOnlyNamedFloor() {
        var events = listen("move");
        var clears = listen("cleared");
        game.warp("mini1", "dungeon", "Apple", "one");
        room(22000);
        assertEquals("client", events.getFirst().get("timing"));
        assertEquals("default", events.getFirst().get("source"));
        assertEquals(2.5, events.getFirst().get("predicted"));
        assertEquals(1600L, clears.getFirst().get("predicted_error"));
        game.warp("mini2", "dungeon", "Apple", "one");
        now += 60_000;
        sidebar(1);
        watcher(OPEN);
        assertEquals(22.1, values.get(KILL_IN).orElseThrow(), 1e-9, "counts to this floor's own time from the greeting on");
        assertEquals("Kill in ~23s", values.get(CARD).orElseThrow().call());
        now += 19000;
        watcher(MOVE);
        assertEquals("learned", events.getLast().get("source"));
        assertEquals("Kill in 3.1s", values.get(CARD).orElseThrow().call());
        assertNotNull(values.get(CARD).orElseThrow().render());
        tracker = game.services().trackers().tracker(Id.of("dungeons.blood"));
        tracker.setLabel("M5.history", HISTORY);
        settings.set(RESET_FLOOR, "F5");
        assertEquals("", settings.get(RESET_FLOOR));
        assertTrue(tracker.label("F5.history").isEmpty());
        assertEquals(HISTORY, tracker.label("M5.history").orElseThrow());
        assertEquals(1.5, values.get(KILL_IN).orElseThrow(), 1e-9);
    }

    @Test
    void theFirstRoomOfAProfileUsesStartingValues() {
        var kills = listen("kill_now");
        chat("The BLOOD DOOR has been opened!");
        assertEquals("Wait for the Watcher", values.get(CARD).orElseThrow().call());
        now = 1000;
        watcher(OPEN);
        assertEquals(20.5, values.get(KILL_IN).orElseThrow());
        scan(head(1, 1));
        now += 200;
        scan(head(1, 2));
        assertEquals(17.1, ((Shape.Outline) shapes().getFirst()).box().center().x(), 1e-9);
        now = 18000;
        scan();
        watcher(MOVE);
        now = 21240;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        now = 21260;
        game.ticks(2);
        assertEquals("default", kills.getFirst().get("source"));
        now = 25000;
        game.ticks(4);
        assertEquals(1, kills.size());
        assertEquals("", values.get(CARD).orElseThrow().call(), "the moment is over");
        assertEquals(List.of("title Kill blood"), game.alerts());
    }

    /** On floors where he talks longer the first mobs must live until his line. */
    @Test
    void aLateLineHoldsTheCall() {
        var kills = listen("kill_now");
        watcher(OPEN);
        now = 25000;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        assertEquals("Wait for his line", values.get(CARD).orElseThrow().call());
        watcher(MOVE);
        assertEquals(1, kills.size());
        assertEquals("Kill now", values.get(CARD).orElseThrow().call());
    }

    @Test
    void theGreetingIsTheZeroHoweverLongTheDoorWasOpen() {
        chat("The BLOOD DOOR has been opened!");
        now = 9000;
        watcher(OPEN);
        assertEquals(20.5, values.get(KILL_IN).orElseThrow());
        assertEquals(0.0, values.get(SECONDS).orElseThrow());
        now = 12000;
        watcher(OPEN);
        assertEquals(17.5, values.get(KILL_IN).orElseThrow(), 1e-9);
    }

    @Test
    void withoutHisLineTheCallComesInTheEnd() {
        var kills = listen("kill_now");
        watcher(OPEN);
        now = 35900;
        game.ticks(2);
        assertTrue(kills.isEmpty());
        now = 36100;
        game.ticks(2);
        assertEquals(1, kills.size());
    }

    @Test
    void aDisconnectKeepsTheRoom() {
        now = 100_000;
        game.warp("mini1DV", "dungeon", "Apple", "one");
        sidebar(20);
        watcher(OPEN);
        now += 5000;
        game.warp("hub1", "dungeon_hub", "Apple", "one");
        now += 5000;
        game.warp("mini1DV", "dungeon", "Apple", "one");
        assertTrue(values.get(PHASE).isEmpty());
        sidebar(30);
        assertEquals("open", values.get(PHASE).orElseThrow());
        assertEquals(10.5, values.get(KILL_IN).orElseThrow(), 1e-9);
        assertTrue(game.session().mobs().wanted());
        now += 60_000;
        game.warp("mini2DV", "dungeon", "Apple", "one");
        sidebar(1, "m2DV");
        assertTrue(values.get(PHASE).isEmpty(), "another run");
    }

    /** The room is known once the player stood in it, wherever the Watcher is and whoever opened the door from afar. */
    @Test
    void theRoomItselfDecidesWhatBelongsToIt() {
        try (var info = values.publish(DungeonRooms.INFO)) {
            int cell = RoomGrid.cell(new Vec3(-20, 64, -20));
            watcher(OPEN);
            info.set(new RoomInfo("Blood", "blood", "1x1", Set.of(cell), null));
            info.clear();
            SeenEntity[] first = {place(1, -28), place(2, -60)}, then = {place(1, -26), place(2, -58)};
            scan(first);
            now += 200;
            scan(then);
            assertEquals(3, shapes().size(), "only the head in the room");
        }
    }

    private SeenEntity place(int id, double x) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:fixture", x, 70, -20, .5, 1, "fixture", 10L);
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

    /** Marc's F5 run of 2026-12-29: "Kill blood" came while he was 128 m away. */
    @Test
    void fromAfarBloodIsQuiet() {
        tracker.setLabel("F5.history", HISTORY);
        watcher(OPEN);
        scan();
        assertEquals(0L, values.get(LEFT).orElseThrow());
        game.accept(new Facts.Entities("Me", 120, 64, 0, List.of()));
        watcher(MOVE);
        for (int i = 0; i < 40; i++) {
            now += 1000;
            game.ticks(20);
        }
        assertEquals(List.of(), game.alerts());
        assertTrue(values.get(LEFT).isEmpty(), "nobody can count the mobs from there");
        assertTrue(values.get(CARD).isEmpty());
        scan();
        game.ticks(2);
        assertTrue(values.get(CARD).isPresent());
    }

}
