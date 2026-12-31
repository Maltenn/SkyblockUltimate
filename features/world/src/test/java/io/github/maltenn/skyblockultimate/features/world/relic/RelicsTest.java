package io.github.maltenn.skyblockultimate.features.world.relic;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelicsTest {
    private static final String ALREADY = "You've already found this relic!";
    private static final String EVERY = "You've already found all the relics!";

    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private Vec3 feet;
    private final List<Map<String, Object>> finds = new ArrayList<>();
    private final List<Map<String, Object>> complete = new ArrayList<>();

    @BeforeEach
    void start() {
        feet = beside(1, 100);
        boot();
    }

    private void boot() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(Relics.MARK, "both");
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Relics.RELIC_FOUND, finds::add);
        triggers.listen(Relics.ALL_FOUND, complete::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        warp("combat_1", 1);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private static Vec3 beside(int relic, double up) { return RelicCatalog.BUNDLED.get(relic - 1).center().add(0, up, 0); }
    private void warp(String island, int profile) {
        game.warp("mini1A", island, profile == 1 ? "Apple" : "Banana", "00000000-0000-0000-0000-00000000000" + profile);
    }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void walk(Vec3 to) {
        feet = to;
        now += 1000;
        game.ticks(20);
    }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    /** Without the line along known ground, which CollectorWaysTest covers. */
    private List<Shape> marks() {
        return shapes().stream().filter(s -> !(s instanceof Shape.Line) && !(s instanceof Shape.Guide)).toList();
    }
    private long count(Class<? extends Shape> type) { return shapes().stream().filter(type::isInstance).count(); }
    private boolean card() { return values.get(RelicCard.CARD).isPresent(); }
    private long found() { return values.get(Relics.FOUND).orElseThrow(); }

    @Test
    void passingByStaysQuiet() {
        assertTrue(shapes().isEmpty());
        walk(beside(9, 3));
        assertEquals(2, shapes().size());
        assertFalse(((Shape.Outline) shapes().getFirst()).throughWalls());
        assertFalse(((Shape.Label) shapes().getLast()).throughWalls());
        assertFalse(card());
        assertTrue(game.services().waypoints().on("combat_1").isEmpty());
        walk(beside(1, 100));
        assertTrue(shapes().isEmpty());
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    @Test
    void pickingSoulsStartsTheGuide() {
        var doing = game.kernel().services().get(Doing.class);
        doing.follow();
        doing.pick(Optional.of(Activity.FISHING));
        walk(beside(1, 100));
        assertFalse(card());
        doing.pick(Optional.of(Activity.SOULS));
        walk(beside(1, 100));
        assertTrue(card());
        assertEquals(1, count(Shape.Beam.class));
    }

    @Test
    void oneRelicOnTheWayIsNoHuntButTwoAreAndSoIsTheCommand() {
        var doing = game.kernel().services().get(Doing.class);
        doing.follow();
        for (int i = 0; i < 5; i++) doing.did(Activity.COMBAT, .5);
        walk(beside(9, 1));
        chat("+10,000 Coins! (1/28 Relics)");
        assertEquals(Optional.of(Activity.COMBAT), doing.now());
        walk(beside(10, 1));
        chat("+10,000 Coins! (2/28 Relics)");
        assertEquals(Optional.of(Activity.SOULS), doing.now());
        doing.pick(Optional.of(Activity.FISHING));
        game.services().modCommands().run("relics");
        assertEquals(Optional.of(Activity.SOULS), doing.now());
    }

    @Test
    void findStartsTheGuide() {
        walk(beside(9, 1));
        chat("+10,000 Coins! (1/28 Relics)");
        var place = RelicCatalog.BUNDLED.get(8);
        assertEquals(List.of(Map.of("index", 9L, "found", 1L, "total", 28L, "left", 27L,
                "x", (long) place.x(), "y", (long) place.y(), "z", (long) place.z())), finds);
        assertTrue(card());
        assertEquals(3, count(Shape.Label.class));
        assertEquals(1, count(Shape.Beam.class));
        var targets = game.services().waypoints();
        assertEquals(3, targets.on("combat_1").size());
        assertEquals(values.get(Relics.DISTANCE).orElseThrow(),
                targets.on("combat_1").getLast().center().distanceTo(feet), .06, "warps lead to the nearest");
        assertTrue(targets.savedOn("combat_1").isEmpty());
        walk(beside(10, 1));
        assertEquals(1.0, values.get(Relics.DISTANCE).orElseThrow());
        chat(ALREADY);
        assertEquals(2, found());
        assertEquals(26L, values.get(Relics.LEFT).orElseThrow());
        assertEquals(1, finds.size());
        assertNotEquals(1.0, values.get(Relics.DISTANCE).orElseThrow());
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    @Test
    void findsWeDidNotSee() {
        chat("+10,000 Coins! (12/28 Relics)");
        assertEquals(0L, finds.getFirst().get("index"));
        assertFalse(finds.getFirst().containsKey("x"));
        assertEquals(12, found());
        assertEquals(12L, values.get(Relics.UNKNOWN).orElseThrow());
        walk(beside(9, 1));
        chat(ALREADY);
        assertEquals(12, found());
        assertEquals(11L, values.get(Relics.UNKNOWN).orElseThrow());
        assertEquals(11, values.get(RelicCard.CARD).orElseThrow().unknown());
    }

    @Test
    void lastFindEndsIt() {
        settings.set(Relics.FIND_LINE, true);
        walk(beside(9, 1));
        chat("+10,000 Coins! (27/28 Relics)");
        chat("+10,000 Coins! (28/28 Relics)");
        chat(EVERY);
        assertEquals(List.of(Map.of("total", 28L)), complete);
        assertTrue(values.get(Relics.DONE).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertFalse(card());
        assertEquals(1, game.said().stream().filter(s -> s.contains("All relics found")).count(), game.said().toString());
        warp("hub", 1);
        warp("combat_1", 1);
        chat(EVERY);
        assertEquals(1, complete.size());
        settings.set(Relics.SHOW_FOUND, true);
        assertEquals(28, count(Shape.Outline.class));
    }

    @Test
    void allFoundLine() {
        chat(EVERY);
        assertEquals(28, found());
        assertEquals(1, complete.size());
        assertTrue(finds.isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void profilesAndRestart() {
        walk(beside(9, 1));
        chat("+10,000 Coins! (5/28 Relics)");
        warp("combat_1", 2);
        assertEquals(0, found());
        assertFalse(card());
        warp("combat_1", 1);
        assertEquals(5, found());
        game.services().flush();
        clean();
        boot();
        assertEquals(5, found());
        assertEquals(4L, values.get(Relics.UNKNOWN).orElseThrow());
        assertFalse(card(), "a new session starts quiet");
        chat(ALREADY);
        assertTrue(card());
        assertEquals(1, finds.size());
    }

    @Test
    void guideEndsHalfAnHourAfterTheLastClick() {
        walk(beside(9, 1));
        chat("+10,000 Coins! (1/28 Relics)");
        warp("hub", 1);
        now += Relics.GUIDES / 2;
        warp("combat_1", 1);
        assertTrue(card(), "a warp does not end it");
        assertEquals(1, count(Shape.Beam.class));
        now += Relics.GUIDES;
        feet = beside(1, 100);
        game.ticks(20);
        assertFalse(card());
        assertTrue(shapes().isEmpty());
        assertTrue(game.services().waypoints().on("combat_1").isEmpty());
        assertEquals("1 of 28 relics found", game.services().modCommands().run("relics").text());
        assertTrue(card());
        assertEquals(1, count(Shape.Beam.class));
    }

    @Test
    void command() {
        var commands = game.services().modCommands();
        assertEquals("0 of 28 relics found", commands.run("relics").text());
        assertFalse(card());
        assertEquals("28 of 28 relics found", commands.run("relics all").text());
        assertTrue(shapes().isEmpty());
        assertEquals("0 of 28 relics found", commands.run("relics none").text());
        assertTrue(card());
        assertFalse(commands.run("relics some").done());
        assertTrue(complete.isEmpty());
    }

    @Test
    void settingsAndCleanup() {
        walk(beside(9, 1));
        chat("+10,000 Coins! (1/28 Relics)");
        settings.set(Relics.BEAM, false);
        assertEquals(0, count(Shape.Beam.class));
        settings.set(Relics.MAX_MARKERS, 1L);
        assertEquals(2, marks().size());
        settings.set(Relics.SHOW_FOUND, true);
        assertEquals(3, marks().size());
        settings.set(Relics.MARKERS, false);
        assertTrue(shapes().isEmpty());
        settings.set(Relics.MARKERS, true);
        feet = null;
        game.ticks(20);
        assertTrue(values.get(Relics.DISTANCE).isEmpty());
        walk(beside(9, 1));
        assertFalse(shapes().isEmpty());
        warp("hub", 1);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(Relics.FOUND).isEmpty());
        chat("+10,000 Coins! (2/28 Relics)");
        assertEquals(1, finds.size());
        warp("combat_1", 1);
        assertEquals(1, found());
        settings.set(Setting.toggle("world.relics.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(game.services().waypoints().on("combat_1").isEmpty());
        assertTrue(values.get(Relics.FOUND).isEmpty());
        assertFalse(game.hud().widgets().contains(Id.of("world.relics")));
    }
}
