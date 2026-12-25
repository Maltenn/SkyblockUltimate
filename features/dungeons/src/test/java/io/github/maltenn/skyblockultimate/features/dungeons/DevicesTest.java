package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DeviceBlocks.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.Devices.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DevicesTest {
    private static final String GREETING = "[BOSS] Goldor: Who dares trespass into my domain?";
    private final Set<String> watched = new HashSet<>();
    private static final String STORM = "[BOSS] Storm: I should have known that I stood no chance.";
    private static final String CHAT = "Alex completed a device! (1/7)";
    private final Vec3 a = new Vec3(4, 65, 0);
    private final List<Map<String, Object>> done = new ArrayList<>(), reset = new ArrayList<>(), hits = new ArrayList<>();
    private Settings settings;
    private ReplayHarness game;
    private Values values;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.devices"))).toList());
        game = ReplayHarness.withServices(folder, (InstantSource) () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.device_done"), done::add);
        game.services().triggers().listen(Id.of("dungeon.device_reset"), reset::add);
        game.services().triggers().listen(Id.of("dungeon.target_hit"), hits::add);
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

    private Facts.SeenEntity block(String id, int x, int y, int z, Double power) {
        return new Facts.SeenEntity(0, Facts.SeenEntity.BLOCK, id, x, y, z, 0, 0, null, null, null, power);
    }

    private void read(int x, Facts.SeenEntity... blocks) {
        game.accept(new Facts.Entities("Alex", x, 64, 0, List.of(blocks)));
    }

    private void plate(int x) { read(x, block(PLATE, 0, 63, 0, null)); }

    private void change(Vec3 p, boolean up) {
        game.kernel().events().post(new BlockChanged(up ? BLUE : EMERALD, up ? EMERALD : BLUE, p, now));
    }

    private void marks(int count) {
        var shapes = game.services().worldShapes().shapes();
        assertEquals(count, shapes.size());
        for (var shape : shapes) assertFalse(assertInstanceOf(Shape.Outline.class, shape).throughWalls());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void quiet() {
        marks(0);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(AT).isEmpty());
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(HITS).isEmpty());
        assertTrue(values.get(UP).isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
    }

    private void released() {
        quiet();
        assertTrue(watched.isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test
    void localHitsAndCompletion() {
        source();
        plate(0);
        change(a, true);
        released();
        game.accept(chat(STORM));
        assertEquals(TARGETS, watched);
        plate(2);
        change(a, true);
        quiet();
        plate(0);
        for (int i = 0; i < 3; i++) {
            Vec3 p = a.add(0, 0, i);
            change(p, true);
            if (i == 0) assertEquals("Ready", values.get(CARD).orElseThrow().count());
            marks(i + 1);
            assertTrue(values.get(UP).orElseThrow());
            now += 500;
            change(p, false);
            marks(i + 1);
        }
        assertEquals(3, hits.size());
        assertEquals(3L, values.get(HITS).orElseThrow());
        settings.set(MARKS_HIT, false);
        marks(0);
        settings.set(MARKS_HIT, true);
        marks(3);
        game.accept(chat(CHAT));
        assertEquals("Done", values.get(CARD).orElseThrow().label());
        assertEquals(List.of(Map.of("device", "target_practice", "hits", 3L, "seconds", 1.5,
                "how", "chat", "by_you", true)), done);
        now += 3000;
        game.ticks(5);
        change(a, true);
        quiet();
    }

    private void levers(int x) {
        read(x, block(LEVER, 3, 65, 0, 0.0), block(LEVER, 3, 65, 1, 1.0),
                block(LEVER, 3, 65, 2, 0.0), block(LEVER, 3, 66, 0, 1.0),
                block(LEVER, 3, 66, 1, null), block(LEVER, 3, 66, 2, 1.0));
    }

    @Test
    void leverStateAndOff() {
        source();
        game.accept(chat(STORM));
        levers(-10);
        quiet();
        levers(0);
        assertEquals(2L, values.get(LEFT).orElseThrow());
        marks(2);
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        marks(2);
        settings.set(LIGHTS, false);
        quiet();
        settings.set(LIGHTS, true);
        levers(0);
        game.accept(chat(CHAT));
        assertEquals("lights_on", done.getFirst().get("device"));
        settings.set(Setting.toggle("dungeons.devices.enabled", true), false);
        game.kernel().features().refresh();
        released();
    }

    @Test
    void pollingGraceAndReset() {
        game.accept(chat(GREETING));
        assertTrue(game.session().mobs().watchedBlocks().contains(EMERALD));
        read(0, block(PLATE, 0, 64, 0, null), block(EMERALD, 4, 65, 0, null));
        read(0, block(PLATE, 0, 64, 0, null));
        assertEquals("~1 hit", values.get(CARD).orElseThrow().count());
        read(1);
        quiet();
        now += 500;
        read(0, block(PLATE, 0, 64, 0, null));
        marks(1);
        read(1);
        now += 1200;
        game.ticks(5);
        assertEquals(List.of(Map.of("device", "target_practice", "hits", 1L)), reset);
        plate(0);
        quiet();
    }

    @Test
    void lifecycleAndTravel() {
        source();
        floor("F5");
        game.accept(chat(STORM));
        game.accept(chat(CHAT));
        released();
        floor("M7");
        game.accept(chat(CHAT));
        assertEquals(TARGETS, watched);
        game.accept(chat("The Core entrance is opening!"));
        game.accept(chat(CHAT));
        released();
        game.accept(chat(SplitCues.ENTRY.examples().getFirst()));
        game.accept(chat(STORM));
        assertEquals(TARGETS, watched);
        game.accept(chat(SplitCues.END.examples().getFirst()));
        released();
        game.accept(new Facts.Location("other", "SKYBLOCK", null, "dungeon", null));
        game.accept(chat(STORM));
        plate(0);
        change(a, true);
        marks(1);
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        released();
        assertTrue(done.isEmpty() && reset.isEmpty());
    }

    @Test
    void fallbackWhenHookFailsAndPowerUnavailable() {
        source();
        game.session().mobs().blockPoweredAvailable(false);
        game.accept(chat(STORM));
        assertEquals(Set.of(PLATE), game.session().mobs().watchedBlocks());
        levers(0);
        quiet();
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return false; }
            public Subscription watch(Set<String> ids) { throw new AssertionError(); }
        });
        plate(0);
        assertEquals(Set.of(PLATE, EMERALD), game.session().mobs().watchedBlocks());
    }

    @Test
    void targetWinsAndSettingsApplyImmediately() {
        source();
        game.accept(chat(STORM));
        read(0, block(PLATE, 0, 64, 0, null), block(LEVER, 3, 65, 0, 0.0),
                block(LEVER, 3, 65, 1, 1.0), block(LEVER, 3, 65, 2, 0.0), block(LEVER, 3, 66, 0, 1.0));
        change(a, true);
        marks(1);
        SafeMarks.check(game, 0x9ECE6A, Tone.SUCCESS, "Shoot");
        assertEquals("target_practice", values.get(AT).orElseThrow());
        assertTrue(values.get(LEFT).isEmpty());
        settings.set(COLOR_TARGET, "123456");
        var shape = (Shape.Outline) game.services().worldShapes().shapes().getFirst();
        assertEquals(0xFF123456, shape.argb());
        settings.set(SHOW_TARGETS, false);
        assertTrue(watched.isEmpty());
        assertEquals("lights_on", values.get(AT).orElseThrow());
        settings.set(Setting.toggle("dungeons.devices.enabled", true), false);
        game.kernel().features().refresh();
        released();
    }

    @Test
    void profileChangeAndUnknownFloor() {
        source();
        game.accept(new Facts.Location("m99", "SKYBLOCK", null, "dungeon", null));
        game.accept(chat(CHAT));
        released();
        game.accept(chat(STORM));
        plate(0);
        change(a, true);
        marks(1);
        floor("F7");
        marks(1);
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged(
                Optional.of("Apple"), "Banana"));
        released();
    }

    @Test
    void markLimitsAndDepth() {
        var positions = new LinkedHashSet<Vec3>();
        for (int i = 0; i < 20; i++) positions.add(a.add(0, i, 0));
        var targets = new DeviceMarks(a, positions, List.of()).shapes(settings);
        var lights = new DeviceMarks(null, Set.of(), List.copyOf(positions)).shapes(settings);
        assertEquals(16, targets.size());
        assertEquals(8, lights.size());
        for (var shape : targets) assertFalse(((Shape.Outline) shape).throughWalls());
        for (var shape : lights) {
            var outline = (Shape.Outline) shape;
            assertFalse(outline.throughWalls());
            assertFalse(outline.filled());
        }
    }

    @Test
    void activeOnArrivalStaysSilent() {
        source();
        game.accept(chat(STORM));
        var active = new Facts.SeenEntity(1, Facts.SeenEntity.NAME_TAG, "Active", 4, 66, 0, .5, 1);
        read(0, active, block(PLATE, 0, 63, 0, null));
        change(a, true);
        quiet();
        read(0, active, block(LEVER, 3, 65, 0, 0.0), block(LEVER, 3, 65, 1, 1.0),
                block(LEVER, 3, 65, 2, 0.0), block(LEVER, 3, 66, 0, 1.0));
        levers(0);
        quiet();
        assertTrue(done.isEmpty());
    }
}
