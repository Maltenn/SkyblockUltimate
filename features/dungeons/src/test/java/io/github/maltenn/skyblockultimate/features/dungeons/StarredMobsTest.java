package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.StarredMobs.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StarredMobsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.starred"))).toList());
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH), only).showNotices();
        // Everything the marks can say. The defaults are in SettingsWordsTest.
        game.kernel().settings().set(StarredMobs.MARK, "name");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        start(10);
    }

    private void start(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String key) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(key), events::add);
        return events;
    }

    private void scan(int x, SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(rows)));
    }

    private SeenEntity body(int id) {
        return new SeenEntity(id, SeenEntity.MOB, "", id * 3, 64, 0, .6, 2);
    }

    private SeenEntity tag(int id) {
        return new SeenEntity(id + 10, SeenEntity.NAME_TAG, "[Lv90] ✯ Zombie 450k/500k❤", id * 3, 66, 0, .5, 1);
    }

    private SeenEntity dead(int id) {
        return new SeenEntity(id, SeenEntity.DEAD, "", id * 3, 64, 0, 0, 0);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void visibleOnlyAndLiveSettings() {
        scan(0, body(1), tag(1));
        assertEquals(1, shapes().size(), "the game writes star and health over him itself");
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(0xffe0af68, outline.argb());
        settings.set(COLOR_STARRED, "112233");
        assertEquals(0xff112233, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(OUTLINE, false);
        assertEquals(List.of(), shapes());
        settings.set(Setting.toggle("dungeons.starred.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void floorTransitionWithoutScoreFeature() {
        scan(0, body(1), tag(1));
        var next = new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F5)"), GameText.of("Time Elapsed: 2s")));
        game.accept(next);
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F5)"), GameText.of("Time Elapsed: 3s"))));
        assertTrue(game.session().mobs().wanted());
        scan(0, body(1), tag(1));
        assertEquals(1L, values.get(STARRED_NEAR).orElseThrow());
    }

    @Test
    void islandScope() {
        scan(0, body(1), tag(1));
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        scan(0, body(1), tag(1));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(STARRED_NEAR).isEmpty());
    }

    @Test
    void looseTagAlertsOnce() {
        var events = listen("dungeon.miniboss_seen");
        settings.set(SOUND, true);
        var boss = new SeenEntity(8, SeenEntity.NAME_TAG, "☠ Shadow Assassin 1.2M❤", 3, 64, 0, .5, 1);
        scan(50, boss);
        assertTrue(events.isEmpty());
        scan(0, boss);
        assertTrue(shapes().isEmpty());
        assertEquals("Shadow Assassin", values.get(MINIBOSS_NEAR).orElseThrow());
        assertEquals("Shadow Assassin · 1.2M HP", values.get(CARD).orElseThrow().nearest());
        assertEquals("Shadow Assassin nearby", values.get(Id.of("sbu.alert.line")).orElseThrow());
        scan(50, boss);
        assertTrue(values.get(MINIBOSS_NEAR).isEmpty());
        scan(0, boss);
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(List.of(Map.of("name", "Shadow Assassin", "health", 1200000L, "distance", 3.0)), events);
    }

    /** The game leaves the tag in the air for about a second. */
    @Test
    void theTagOfADeadMobIsNoMob() {
        var events = listen("dungeon.miniboss_seen");
        settings.set(SOUND, true);
        var boss = new SeenEntity(8, SeenEntity.NAME_TAG, "☠ Shadow Assassin 1.2M❤", 3, 66, 0, .5, 1);
        scan(0, body(1), boss, body(2), tag(2));
        assertEquals(1, events.size());
        scan(0, dead(1), boss, dead(2), tag(2));
        scan(0, boss, tag(2));
        assertEquals(1, events.size(), "it is dead, not another one");
        assertEquals(List.of("sound PING"), game.alerts());
        assertTrue(values.get(MINIBOSS_NEAR).isEmpty());
        assertEquals(0L, values.get(STARRED_NEAR).orElseThrow());
        assertEquals(1L, values.get(STARRED_KILLS).orElseThrow());
        assertEquals(1L, values.get(MINIBOSS_KILLS).orElseThrow());
    }

    @Test
    void deathsAndRestarts() {
        var events = listen("dungeon.starred_killed");
        scan(0, body(1), tag(1), body(2), tag(2));
        scan(0, dead(1), body(2), tag(2));
        assertEquals(1L, values.get(STARRED_NEAR).orElseThrow());
        assertTrue(values.get(STARRED_LAST).orElseThrow());
        assertEquals("Last ✯", ((Shape.Label) shapes().getLast()).text());
        scan(0, dead(2));
        assertEquals(2, events.size());
        assertEquals(Map.of("name", "Zombie", "kind", "starred", "kills", 2L, "last", true), events.getLast());
        assertEquals(2L, values.get(STARRED_KILLS).orElseThrow());
        assertFalse(values.get(STARRED_LAST).orElseThrow());
        start(1);
        assertEquals(0L, values.get(STARRED_KILLS).orElseThrow());
        scan(0, body(1), tag(1));
        assertFalse(values.get(STARRED_LAST).orElseThrow());
        try (var floor = values.publish(DungeonRun.FLOOR)) {
            floor.set("F7");
            scan(0, body(1), tag(1));
            scan(0, dead(1));
            floor.set("F6");
            assertEquals(0L, values.get(STARRED_KILLS).orElseThrow());
        }
    }

    private SeenEntity bat(int id, double x, double health) {
        return new SeenEntity(id, SeenEntity.BODY, "minecraft:bat", x, 65, 0, .5, .9, "", 10L, health, health);
    }

    @Test
    void secretBatsOnlyAndOnlyNear() {
        scan(0, bat(1, 5, 100), bat(2, 6, 6), bat(3, 40, 100));
        assertEquals(2, shapes().size());
        assertFalse(assertInstanceOf(Shape.Outline.class, shapes().getFirst()).throughWalls());
        assertEquals("Bat", ((Shape.Label) shapes().getLast()).text());
        assertEquals(0L, values.get(STARRED_NEAR).orElseThrow(), "no star");
        settings.set(BATS, false);
        assertTrue(shapes().isEmpty());
        settings.set(BATS, true);
        scan(0, bat(1, 5, 200));
        assertEquals(2, shapes().size(), "twice the health under Derpy");
        scan(0);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void theCountGoesOnAfterADisconnect() {
        game.warp("mini1DV", "dungeon", "Apple", "one");
        run(100, "m1DV");
        scan(0, body(1), tag(1));
        scan(0, dead(1));
        assertEquals(1L, values.get(STARRED_KILLS).orElseThrow());
        game.warp("mini1DV", "dungeon", "Apple", "one");
        run(110, "m1DV");
        assertEquals(1L, values.get(STARRED_KILLS).orElseThrow());
        game.warp("mini2DV", "dungeon", "Apple", "one");
        run(1, "m2DV");
        assertEquals(0L, values.get(STARRED_KILLS).orElseThrow());
    }

    private void run(int seconds, String server) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 " + server),
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
        game.ticks(5);
    }
}
