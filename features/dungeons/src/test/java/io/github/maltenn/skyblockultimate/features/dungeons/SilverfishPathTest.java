package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SilverfishPath.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.SilverfishScan.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SilverfishPathTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertFalse(game.session().mobs().watchedBodies().contains(SILVERFISH));
        tab("✦");
        assertTrue(game.session().mobs().watchedBodies().contains(SILVERFISH));
        assertEquals(new io.github.maltenn.skyblockultimate.domain.world.MobState.Wide(FLOOR, 24, 3),
                game.session().mobs().wideReach().orElseThrow());
    }

    private void tab(String state) {
        game.accept(DungeonsTest.tab("10", 2, 1, 0, "Ice Path: [" + state + "]"));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.silverfish_" + suffix), events::add);
        return events;
    }

    private void scan(int x, int z) {
        var rows = new ArrayList<SeenEntity>();
        if (x >= 0) rows.add(new SeenEntity(1, SeenEntity.BODY, SILVERFISH, x + .5, 1, z + .5, .4, .3));
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 5; j++) {
                boolean open = (i == 3 && j == 0) || (i > 0 && i < 4 && j > 0 && j < 4);
                rows.add(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:ice", i, 0, j, 0, 0,
                        open ? "minecraft:air" : "minecraft:stone", null));
            }
        }
        game.accept(new Facts.Entities("Me", 2, 1, 4, rows));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void cleared() {
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertFalse(game.session().mobs().watchedBodies().contains(SILVERFISH));
        assertTrue(shapes().isEmpty());
        assertSame(Element.EMPTY, content(values));
        for (var key : List.of(LEFT, EXACT, NEXT)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void followsSettledStopsAndCompletesOnlyOnce() {
        var found = listen("found");
        var push = listen("push");
        var done = listen("done");
        scan(2, 2);
        scan(2, 2);
        assertEquals("plan", values.get(STATE).orElseThrow());
        assertEquals("east", values.get(NEXT).orElseThrow());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(List.of(Map.of("pushes", 2L, "exact", true)), found);
        var original = List.copyOf(shapes());
        assertFalse(original.isEmpty());
        SafeMarks.words(game, "1");
        for (var shape : original) assertFalse(switch (shape) {
            case Shape.Line l -> l.throughWalls();
            case Shape.Label l -> l.throughWalls();
            case Shape.Outline o -> o.throughWalls();
            default -> true;
        });
        scan(3, 2);
        assertEquals("sliding", values.get(STATE).orElseThrow());
        assertEquals(original, shapes());
        assertTrue(push.isEmpty());
        scan(3, 2);
        assertEquals(List.of(Map.of("left", 1L, "on_plan", true)), push);
        assertEquals("north", values.get(NEXT).orElseThrow());
        scan(3, 1);
        scan(3, 0);
        assertTrue(done.isEmpty());
        scan(3, 0);
        assertEquals("done", values.get(STATE).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertNotSame(Element.EMPTY, content(values));
        tab("✦");
        tab("✔");
        cleared();
        assertEquals(List.of(Map.of("seconds", 0L, "pushes", 2L)), done);
    }

    @Test
    void wrongHitAndMissingFish() {
        var off = listen("off_plan");
        scan(2, 2);
        scan(1, 2);
        scan(1, 2);
        assertEquals(List.of(Map.of("left", 2L)), off);
        assertEquals("east", values.get(NEXT).orElseThrow());
        scan(-1, 0);
        assertEquals("reading", values.get(STATE).orElseThrow());
        assertTrue(shapes().isEmpty());
        scan(1, 2);
        assertFalse(shapes().isEmpty());
        tab("✔");
        assertEquals("done", values.get(STATE).orElseThrow());
        cleared();
    }

    @Test
    void displaySettingsAndDisable() {
        scan(2, 2);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        assertEquals(2L, values.get(LEFT).orElseThrow());
        settings.set(FULL_PATH, false);
        settings.set(HIT_MARKS, false);
        assertTrue(shapes().stream().noneMatch(Shape.Label.class::isInstance));
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(Setting.toggle("dungeons.silverfish.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(STATE).isEmpty());
        cleared();
    }

    @Test
    void failureAndDeparture() {
        scan(2, 2);
        tab("✖");
        cleared();
        assertTrue(values.get(STATE).isEmpty());
        tab("✦");
        scan(2, 2);
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        cleared();
        assertTrue(values.get(STATE).isEmpty());
    }
}
