package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.dungeons.SimonSays.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class SimonSaysTest {
    private static final String LIGHT = "minecraft:sea_lantern", BUTTON = "minecraft:stone_button";
    private static final String GREETING = "[BOSS] Goldor: Who dares trespass into my domain?";
    private final Set<String> watched = new HashSet<>();
    private final Vec3 a = new Vec3(0,0,0), b = a.add(1,0,0), c = a.add(2,0,0);
    private ReplayHarness game;
    private Values values;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.simon_says"))).toList());
        game = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        floor("F7");
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void source() {
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
    }

    private void show(Vec3... cells) {
        var events = game.kernel().events();
        events.post(new BlockChanged(BUTTON, "minecraft:air", a.add(0,0,1), now));
        for (var cell : cells) events.post(new BlockChanged("minecraft:obsidian", LIGHT, cell, now));
        for (var cell : cells) events.post(new BlockChanged(LIGHT, "minecraft:obsidian", cell, now));
        events.post(new BlockChanged("minecraft:air", BUTTON, a.add(0,0,1), now));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void press(Vec3 cell) {
        game.kernel().events().post(new BlockUsed(BUTTON, cell.add(0,0,1), now));
    }

    private void mark(Vec3 cell) {
        var shapes = game.services().worldShapes().shapes();
        for (var shape : shapes) {
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
            else assertFalse(assertInstanceOf(Shape.Label.class, shape).throughWalls());
        }
        var first = assertInstanceOf(Shape.Outline.class, shapes.getFirst());
        assertEquals(0xFF9ECE6A, first.argb());
        assertEquals(cell.z() + 1, first.box().min().z(), .001);
        assertEquals(cell.x() + .3, first.box().min().x(), .001);
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.simon_" + suffix), events::add);
        return events;
    }

    @Test
    void live() {
        source();
        var stages = listen("stage");
        var wrong = listen("wrong");
        assertTrue(watched.isEmpty());
        game.accept(chat(GREETING));
        assertEquals(Set.of(LIGHT, BUTTON), watched);
        assertFalse(game.session().mobs().wanted());
        show(a);
        press(a);
        assertEquals("Watch", values.get(CARD).orElseThrow().label());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        show(a,b);
        assertEquals(2, stages.size());
        assertEquals(2L, values.get(STAGE).orElseThrow());
        assertEquals("A1 B1", values.get(SEQUENCE).orElseThrow());
        assertEquals("A1", values.get(NEXT).orElseThrow());
        mark(a);
        SafeMarks.words(game);
        game.kernel().settings().set(NUMBERS, false);
        SafeMarks.words(game, "1", "2");
        game.kernel().settings().set(NUMBERS, true);
        press(a);
        mark(b);
        assertEquals(1L, values.get(LEFT).orElseThrow());
        press(a);
        assertEquals("B1", wrong.getFirst().get("expected"));
        assertEquals("Simon Says: wrong button", values.get(
                io.github.maltenn.skyblockultimate.api.value.ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        show(a,c);
        assertEquals(true, stages.getLast().get("repaired"));
        assertEquals("A1 B1 C1", values.get(SEQUENCE).orElseThrow());
        game.accept(chat("The Core entrance is opening!"));
        assertTrue(watched.isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void settingsAndOwnCompletion() {
        source();
        var done = listen("done");
        game.accept(chat(GREETING));
        show(a,b,c,b);
        var settings = game.kernel().services().get(Settings.class);
        settings.set(MARKS, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(COLOR_NEXT, "112233");
        settings.set(MARKS, true);
        assertEquals(0xFF112233, assertInstanceOf(Shape.Outline.class,
                game.services().worldShapes().shapes().getFirst()).argb());
        for (var cell : List.of(a,b,c,b)) press(cell);
        assertEquals(true, done.getFirst().get("by_you"));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void quietCompletion() {
        source();
        var done = listen("done");
        floor("M7");
        game.accept(chat("Bob completed a device! (1/7)"));
        show(a,b,c,b);
        now = 20_000;
        game.ticks(5);
        assertEquals(false, done.getFirst().get("by_you"));
        assertEquals("Done", values.get(CARD).orElseThrow().label());
        now += 5000;
        game.ticks(5);
        assertTrue(values.get(CARD).isEmpty());
        now += 25_000;
        game.ticks(5);
        assertTrue(watched.isEmpty());
    }

    @Test
    void fallback() {
        game.accept(chat(GREETING));
        assertEquals("polled", values.get(TIMING).orElseThrow());
        assertTrue(game.session().mobs().wanted());
        assertEquals(Set.of(LIGHT, BUTTON), game.session().mobs().watchedBlocks());
        game.accept(chat("The Core entrance is opening!"));
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void gates() {
        source();
        floor("F5");
        game.accept(chat(GREETING));
        assertTrue(watched.isEmpty());
        floor("F7");
        game.kernel().services().get(Settings.class).set(Setting.toggle("dungeons.simon_says.enabled", true), false);
        game.kernel().features().refresh();
        game.accept(chat(GREETING));
        show(a);
        assertTrue(watched.isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void poll(boolean buttons, Vec3... lit) {
        var seen = new ArrayList<SeenEntity>();
        for (var cell : lit) seen.add(new SeenEntity(0, SeenEntity.BLOCK, LIGHT, cell.x(), cell.y(), cell.z(), 0, 0));
        for (int x = 0; buttons && x < 4; x++) for (int y = 0; y > -4; y--)
            seen.add(new SeenEntity(0, SeenEntity.BLOCK, BUTTON, x, y, 1, 0, 0));
        game.accept(new Facts.Entities("Me", 1, 0, 3, seen));
        now += 250;
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void polledShowingIsGuidedAndMarkedAsGuess() {
        game.accept(chat(GREETING));
        var stages = listen("stage");
        poll(true);
        assertTrue(values.get(CARD).isEmpty(), "nothing lit yet");
        poll(false, a);
        poll(false);
        poll(false, b);
        assertTrue(game.services().worldShapes().shapes().isEmpty(), "never while it is still showing");
        poll(true);
        assertEquals("polled", stages.getFirst().get("timing"));
        var card = values.get(CARD).orElseThrow();
        assertEquals("Stage 2/4", card.stage());
        assertEquals("Press 1/2", card.label());
        assertEquals("A1 B1", values.get(SEQUENCE).orElseThrow());
        mark(a);
        press(a);
        mark(b);
        press(b);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void blockEventsThatStopFallBackToPolling() {
        boolean[] works = {true};
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return works[0]; }
            public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
        game.accept(chat(GREETING));
        assertEquals("event", values.get(TIMING).orElseThrow());
        works[0] = false;
        game.ticks(5);
        assertEquals("polled", values.get(TIMING).orElseThrow());
        assertTrue(watched.isEmpty());
        assertEquals(Set.of(LIGHT, BUTTON), game.session().mobs().watchedBlocks());
    }

    @Test
    void aWrongPressIsSilentWhenTheWarningIsOff() {
        source();
        var wrong = listen("wrong");
        game.kernel().services().get(Settings.class).set(ALERT_WRONG, false);
        game.accept(chat(GREETING));
        show(a, b);
        press(b);
        assertEquals("A1", wrong.getFirst().get("expected"));
        assertEquals("Wrong button", values.get(CARD).orElseThrow().label());
        assertTrue(game.said().isEmpty(), game.said().toString());
    }

    @Test
    void quickStartsBeforeAndDuringTheFirstShowing() {
        source();
        game.accept(chat(GREETING));
        var events = game.kernel().events();
        var start = new BlockUsed(BUTTON, new Vec3(-1, 0, 1), now);
        events.post(start);
        for (var cell : List.of(a, b, c)) {
            events.post(new BlockChanged("minecraft:obsidian", LIGHT, cell, now));
            if (cell != c) events.post(start);
        }
        events.post(new BlockChanged("minecraft:air", BUTTON, a.add(0,0,1), now));
        assertEquals(2L, values.get(STAGE).orElseThrow());
        mark(b);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void deviceThatWentQuietSaysSo() {
        source();
        game.accept(chat(GREETING));
        show(a, b);
        assertEquals("Stage 2/4", values.get(CARD).orElseThrow().stage());
        game.kernel().events().post(new BlockChanged(BUTTON, "minecraft:air", a.add(0,0,1), now));
        now += 3000;
        game.ticks(5);
        assertEquals("stopped", values.get(STATE).orElseThrow());
        assertEquals("Stopped", values.get(CARD).orElseThrow().label());
        show(c);
        assertEquals("input", values.get(STATE).orElseThrow());
        assertEquals("Stage 1/4", values.get(CARD).orElseThrow().stage());
    }
}
