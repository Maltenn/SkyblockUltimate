package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftSnake.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftSnakeTest {
    private static final String AIR = "minecraft:air", STONE = "minecraft:stone", LAPIS = SnakeWatch.LAPIS;
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> moves = new ArrayList<>(), calms = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private int releases;
    private boolean available = true;
    private final Set<String> watched = new HashSet<>();
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_snake"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules).showNotices();
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return available; }
            public Subscription watch(Set<String> ids) {
                assertTrue(Collections.disjoint(ids, watched));
                watched.addAll(ids);
                return () -> {
                    releases++;
                    watched.removeAll(ids);
                };
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(.5, 64.5, .5)); }
        });
        settings = game.kernel().settings();
        settings.set(RiftSnake.CLEARED_LINE, true);
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(MOVING, moves::add);
        game.services().triggers().listen(CLEARED, events::add);
        game.services().triggers().listen(CALMED, calms::add);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "rift");
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void change(int x, String from, String to) {
        game.kernel().events().post(new BlockChanged(from, to, new Vec3(x, 64, 0), now));
    }


    private void hold(String id) { held.set(TimiteSignalsTest.item(id)); }

    private List<Shape> shapes() {
        var all = game.services().worldShapes().shapes();
        for (var shape : all) {
            if (shape instanceof Shape.Label l) assertFalse(l.throughWalls());
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
        }
        return all;
    }

    private boolean filled(int x) {
        var box = Box.block(x, 64, 0);
        return shapes().stream().anyMatch(s -> s instanceof Shape.Outline o && o.filled() && o.box().equals(box)
                || s instanceof Shape.Slide m && m.filled() && m.to().equals(box));
    }

    private boolean label(String text) {
        return shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals(text));
    }

    private void crawl() {
        area("Living Cave");
        change(2, STONE, LAPIS);
        now += 100;
        change(3, STONE, LAPIS);
        change(2, LAPIS, SnakeWatch.GLASS);
    }

    private void waitFor(long duration) {
        now += duration;
        game.ticks(5);
    }

    private void quiet() {
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(SnakeCard.KEY).isEmpty());
    }

    @Test
    void scopeRecoveryAndCleanup() {
        area("Wyld Woods");
        assertTrue(watched.isEmpty());
        available = false;
        area("Living Stillness");
        assertTrue(watched.isEmpty());
        assertFalse(game.session().mobs().wanted());
        available = true;
        waitFor(250);
        assertEquals(Set.of(LAPIS, SnakeWatch.GLASS), watched);
        assertTrue(game.session().mobs().wanted());
        hold(PUNGI);
        quiet();
        crawl();
        assertTrue(releases > 0);
        change(3, LAPIS, "minecraft:cyan_stained_glass");
        assertTrue(watched.contains("minecraft:cyan_stained_glass"));
        assertEquals("minecraft:cyan_stained_glass", values.get(BODY).orElseThrow());
        area("Wyld Woods");
        quiet();
        assertTrue(watched.isEmpty());
        crawl();
        settings.set(Setting.toggle("world.rift_snake.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
        assertTrue(watched.isEmpty());
        assertFalse(game.session().mobs().wanted());
        for (var key : List.of(COUNT, STATE, DISTANCE, BLOCKS, BODY, CALM_MS)) assertTrue(values.get(key).isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void onlyRelevantToolsGuideAndSoloCanBeDisabled() {
        crawl();
        quiet();
        assertEquals(2L, values.get(BLOCKS).orElseThrow());
        hold(PUNGI);
        assertTrue(filled(3));
        assertTrue(label("Aim pungi"));
        assertEquals(3, values.get(SnakeCard.KEY).orElseThrow().distance());
        hold("SELF_RECURSIVE_PICKAXE");
        assertFalse(filled(2));
        assertTrue(label("Moving"));
        waitFor(300);
        assertEquals(1, calms.size());
        assertTrue(label("Break · 2 left"));
        assertTrue(filled(2));
        assertFalse(filled(3));
        game.services().setInventory(test -> test.test(TimiteSignalsTest.item(PUNGI))
                || test.test(TimiteSignalsTest.item("CHRONO_PICKAXE")));
        game.ticks(40);
        assertTrue(filled(2) && filled(3));
        settings.set(SOLO, false);
        assertFalse(filled(3));
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(CARD, false);
        quiet();
    }

    @Test
    void marksRespectRangeAndLimitWithoutLosingNearbyValues() {
        hold(PUNGI);
        crawl();
        change(12, STONE, LAPIS);
        assertTrue(filled(12));
        SafeMarks.words(game, "New");
        settings.set(MAX_SNAKES, 1L);
        assertFalse(filled(12));
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertEquals(1, values.get(SnakeCard.KEY).orElseThrow().others().size());
        settings.set(RANGE, 8L);
        assertEquals(1L, values.get(COUNT).orElseThrow());
        change(12, LAPIS, AIR);
        assertTrue(events.isEmpty());
        available = false;
        waitFor(250);
        quiet();
        assertTrue(watched.isEmpty());
    }

    @Test
    void onlyLocalClearGetsLine() {
        hold("EON_PICKAXE");
        crawl();
        change(2, SnakeWatch.GLASS, STONE);
        change(3, LAPIS, AIR);
        assertEquals(Map.of("blocks", 2L, "by_you", false), events.getFirst());
        assertTrue(values.get(LINE).isEmpty());
        crawl();
        waitFor(400);
        for (int x : List.of(2, 3)) {
            String id = x == 2 ? SnakeWatch.GLASS : LAPIS;
            game.kernel().events().post(new BlockBroken(id, new Vec3(x, 64, 0), now));
            change(x, id, AIR);
            if (x == 2) assertEquals(1, values.get(SnakeCard.KEY).orElseThrow().broken());
        }
        assertEquals(2, events.size());
        assertEquals(Map.of("blocks", 2L, "by_you", true), events.getLast());
        assertEquals("Snake cleared · 2 blocks", values.get(LINE).orElseThrow());
        quiet();
    }

    @Test
    void measuredAfterThreeResumesAndLinesOptIn() {
        hold("ANTI_SENTIENT_PICKAXE");
        crawl();
        for (int x = 4; x <= 6; x++) {
            waitFor(1250);
            assertTrue(values.get(CALM_MS).isEmpty());
            assertTrue(values.get(SnakeCard.KEY).orElseThrow().samples() < 3);
            change(x, STONE, LAPIS);
        }
        assertEquals(3, moves.size());
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(1000L, values.get(CALM_MS).orElseThrow());
        settings.set(MOVING_LINE, true);
        game.services().setInventory(test -> true);
        waitFor(1000);
        game.ticks(40);
        assertTrue(label("Break · switch soon"));
        assertEquals(3, values.get(SnakeCard.KEY).orElseThrow().samples());
        change(7, STONE, LAPIS);
        assertEquals("Snake moving", values.get(LINE).orElseThrow());
        assertEquals(4, moves.size());
    }

    private Shape.Slide slide() {
        return shapes().stream().filter(Shape.Slide.class::isInstance).map(Shape.Slide.class::cast)
                .findFirst().orElseThrow();
    }

    @Test
    void headAndTailSlide() {
        hold(PUNGI);
        crawl();
        assertEquals(new Shape.Slide(Box.block(2, 64, 0), Box.block(3, 64, 0), 100, 200, 0xC0FFD35A, true), slide());
        now += 100;
        change(4, STONE, LAPIS);
        hold("EON_PICKAXE");
        waitFor(400);
        assertTrue(shapes().contains(new Shape.Outline(Box.block(2, 64, 0), 0xC07BE87B, true, false)));
        long broken = now;
        game.kernel().events().post(new BlockBroken(LAPIS, new Vec3(2, 64, 0), now));
        change(2, SnakeWatch.GLASS, AIR);
        assertTrue(shapes().contains(new Shape.Slide(Box.block(2, 64, 0), Box.block(3, 64, 0), broken, 300,
                0xC07BE87B, true)), shapes().toString());
    }

    /** The blocks around the crawled snake at x 2 and 3: stone, with air only above the given x. */
    private void around(int openAt) {
        var requests = game.session().mobs().areaRequests();
        assertEquals(1, requests.size());
        var box = requests.getFirst();
        var ids = new ArrayList<String>();
        for (int z = 0; z < box.z(); z++) for (int y = 0; y < box.y(); y++) for (int x = 0; x < box.x(); x++) {
            boolean above = z == 1 && y == 2 && box.min().x() + x == openAt;
            ids.add(above ? AIR : STONE);
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0,
                List.of(AreaFact.encode(new BlockArea(box.min(), box.x(), box.y(), box.z(), ids)))));
    }

    @Test
    void aBlockWithoutAirIsNotATarget() {
        hold("EON_PICKAXE");
        crawl();
        waitFor(400);
        assertTrue(label("Break · 2 left"));
        around(3);
        assertTrue(label("Not touching air"));
        assertEquals("no_air", values.get(STATE).orElseThrow());
        assertTrue(values.get(SnakeCard.KEY).orElseThrow().enclosed());
        assertFalse(filled(2));
        area("Wyld Woods");
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        quiet();
    }

    @Test
    void missingScanAndServerResetNeverClear() {
        hold(PUNGI);
        crawl();
        game.session().mobs().blocksAvailable(true);
        game.kernel().events().post(new MobsUpdated(List.of()));
        now += 1100;
        game.kernel().events().post(new MobsUpdated(List.of()));
        quiet();
        crawl();
        location("mini2B", "rift");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/17/26 mini2B"), GameText.of("\u23e3 Living Cave"))));
        quiet();
        assertTrue(events.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    /** The server takes the block the player digs, and the client predicts no break. */
    private void serverMined(String block, Vec3 at, String to, long millis) {
        game.session().minedBlocks().digging(at, millis);
        game.session().minedBlocks().changed(block, to, at, millis);
        game.kernel().events().post(new BlockChanged(block, to, at, millis));
    }

    @Test
    void clearIsYoursWhenOnlyTheServerTakesTheBlocks() {
        hold("ANTI_SENTIENT_PICKAXE");
        crawl();
        waitFor(400);
        serverMined(SnakeWatch.GLASS, new Vec3(2, 64, 0), STONE, now);
        assertEquals(1, values.get(SnakeCard.KEY).orElseThrow().broken());
        serverMined(LAPIS, new Vec3(3, 64, 0), STONE, now);
        assertEquals(Map.of("blocks", 2L, "by_you", true), events.getLast());
        quiet();
    }
}
