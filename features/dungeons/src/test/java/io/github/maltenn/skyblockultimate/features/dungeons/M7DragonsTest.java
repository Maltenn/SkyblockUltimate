package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.M7Dragons.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DragonKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class M7DragonsTest {
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = new Vec3(-100, 10, -100);
    private long now;
    private int watches;
    private boolean packets = true;
    private final List<BodyDeath> deaths = new ArrayList<>();
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private final List<Map<String, Object>> spawned = new ArrayList<>();
    private final List<Map<String, Object>> spawning = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.m7_dragons"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return packets; }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of(DragonSpawn.FLAME), ids);
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        game.kernel().events().subscribe(Id.of("test"), BodyDeath.class, EventPriority.NORMAL, deaths::add);
        game.services().triggers().listen(Id.of("dungeon.dragon_killed"), kills::add);
        game.services().triggers().listen(Id.of("dungeon.dragon_spawned"), spawned::add);
        game.services().triggers().listen(Id.of("dungeon.dragon_spawning"), spawning::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
        floor("M7");
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void location(String mode) {
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, mode, null));
    }

    private void floor(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + name + ")"), GameText.of("Time Elapsed: 1m"))));
    }

    private void enter() {
        game.accept(new Facts.Chat(GameText.of("[BOSS] Necron: All this, for nothing..."), false));
    }

    private void flame(DragonKind k) { game.kernel().events().post(DragonSpawnTest.packet(k)); }
    private void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            now += 50;
            game.ticks(1);
        }
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Alex", 60, 10, 90, List.of(rows)));
    }

    private SeenEntity body(double hp) {
        return new SeenEntity(155, SeenEntity.BODY, DragonBoard.TYPE, 27, 14, 59, 16, 8, null, null, hp, 200.0);
    }

    private void clear() {
        assertEquals(0, watches);
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (var key : List.of(PRIORITY, PRIORITY_HEALTH, PRIORITY_TICKS, ALIVE, SPAWNING,
                LAST, LAST_SECONDS, BEST, CARD)) assertTrue(values.get(key).isEmpty());
    }

    @Test void fallbackAndFloor() {
        advance(20);
        clear();
        feet = new Vec3(60, 10, 90);
        advance(20);
        assertEquals(1, watches);
        floor("F7");
        enter();
        flame(RED);
        advance(20);
        clear();
    }

    @Test void mage() { split("mage", GREEN); }
    @Test void archer() { split("archer", PURPLE); }

    private void split(String role, DragonKind target) {
        enter();
        var cls = values.publish(Teammates.MY_CLASS);
        cls.set(role);
        flame(GREEN);
        advance(4);
        flame(PURPLE);
        assertEquals(target.id, values.get(PRIORITY).orElseThrow());
        assertEquals(target, values.get(CARD).orElseThrow().rows().getFirst().kind());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Label.class::isInstance));
        advance(12);
        assertEquals(2, spawning.size());
        assertTrue(spawning.stream().allMatch(row -> Boolean.TRUE.equals(row.get("split"))));
        assertEquals(List.of("title " + target.label + " spawning"), game.alerts());
        var power = values.publish(POWER);
        power.set(17L);
        advance(2);
        assertEquals("purple", values.get(PRIORITY).orElseThrow(), "too weak to split, so everyone takes the same");
        values.publish(TIME).set(1L);
        advance(2);
        assertEquals(target.id, values.get(PRIORITY).orElseThrow(), "Time lifts 17 to 19.5");
    }

    @Test void observedDeathOnlyOnceAndEnd() {
        enter();
        flame(RED);
        advance(100);
        scan(body(1e9));
        advance(2);
        scan(body(620e6));
        advance(38);
        assertEquals("620M", values.get(CARD).orElseThrow().rows().getFirst().value());
        assertEquals(620000000L, values.get(PRIORITY_HEALTH).orElseThrow());
        var dead = new SeenEntity(155, SeenEntity.DEAD, null, 27,14,59,0,0, DragonBoard.TYPE, 140L);
        scan(dead);
        scan(dead);
        assertEquals(List.of(new BodyDeath(155, DragonBoard.TYPE, 140)), deaths);
        assertEquals(1, kills.size());
        assertEquals(true, kills.getFirst().get("real"));
        assertEquals(2.0, values.get(BEST).orElseThrow());
        assertEquals(2.0, values.get(LAST_SECONDS).orElseThrow());
        assertEquals("red", values.get(LAST).orElseThrow());
        assertEquals(List.of("title Red spawning"), game.alerts());
        flame(BLUE);
        game.accept(new Facts.Chat(GameText.of(" ☠ Defeated Necron in 6m 23s"), false));
        feet = RED.spawn;
        advance(20);
        clear();
    }

    @Test void dangerOnceAndStatueCannotRecord() {
        enter();
        var warnings = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.dragons_danger"), warnings::add);
        for (var kind : List.of(RED, GREEN, BLUE, PURPLE)) flame(kind);
        advance(100);
        flame(ORANGE);
        flame(ORANGE);
        advance(24);
        assertEquals(List.of(Map.of("alive", 4L)), warnings);
        assertEquals(List.of("title Red spawning", "title Fifth dragon in 5s"), game.alerts());
        game.kernel().events().post(new BlockChanged("minecraft:stone", "minecraft:air", RED.statue, now));
        assertEquals(false, kills.getFirst().get("real"));
        assertTrue(values.get(BEST).isEmpty());
    }

    @Test void recordsArePerColourAndIgnoreOutOfRangeTimes() {
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("dungeons.m7_dragons"));
        var book = new DragonBook(tracker);
        assertEquals(0, book.record(RED, .99).best());
        assertEquals(300, book.record(RED, 300).best());
        assertTrue(book.record(RED, 1).improved());
        assertEquals(1, book.record(RED, 10).best());
        assertEquals(1, book.record(RED, 301).best());
        assertEquals(10, tracker.total("red_last"));
        assertEquals(12, book.record(BLUE, 12).best());
    }

    @Test void absenceCannotConfirm() {
        enter();
        flame(RED);
        advance(100);
        scan(body(1));
        advance(2);
        scan();
        advance(50);
        assertTrue(deaths.isEmpty());
        assertEquals(false, kills.getFirst().get("real"));
        assertEquals(-1.0, kills.getFirst().get("seconds"));
        assertTrue(values.get(BEST).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test void silentReentryAndLegacyDeath() {
        enter();
        flame(RED);
        location("dungeon_hub");
        clear();
        packets = false;
        location("dungeon");
        floor("M7");
        enter();
        flame(RED);
        scan(body(1e9));
        advance(2);
        assertEquals(1L, values.get(ALIVE).orElseThrow());
        assertTrue(values.get(CARD).isPresent());
        assertTrue(spawned.isEmpty());
        assertTrue(game.alerts().isEmpty());
        advance(40);
        scan(new SeenEntity(155, SeenEntity.DEAD, null, 27,14,59,0,0));
        assertEquals(1, deaths.size());
        assertEquals(-1.0, kills.getFirst().get("seconds"));
        assertTrue(values.get(BEST).isEmpty());
    }

    private void king() {
        game.accept(new Facts.Chat(GameText.of("[BOSS] Wither King: I have more of those."), false));
    }

    private void statue(DragonKind k) {
        game.kernel().events().post(new BlockChanged("minecraft:cobblestone_slab", "minecraft:air", k.statue, now));
    }

    private void kill(DragonKind k, int id) {
        flame(k);
        advance(100);
        scan(new SeenEntity(id, SeenEntity.BODY, DragonBoard.TYPE, k.spawn.x(), 14, k.spawn.z(), 16, 8, null, null, 1e9, 200.0));
        advance(2);
        scan(new SeenEntity(id, SeenEntity.DEAD, null, k.spawn.x(), 14, k.spawn.z(), 0, 0, DragonBoard.TYPE, 140L));
    }

    @Test void countsStatuesAndTellsAMiss() {
        enter();
        kill(RED, 200);
        king();
        statue(RED);
        statue(RED);
        assertEquals(1L, values.get(DONE).orElseThrow());
        kill(BLUE, 201);
        advance(45);
        var line = values.get(Id.of("sbu.alert.line")).orElseThrow();
        assertEquals("Blue missed its statue, it spawns again", line);
        assertEquals(1L, values.get(DONE).orElseThrow());
        kill(BLUE, 202);
        king();
        assertEquals(2L, values.get(DONE).orElseThrow());
        flame(GREEN);
        advance(2);
        assertTrue(values.get(CARD).orElseThrow().render().toString().contains("2/5 done"));
    }

    @Test void secondRunWithoutRestartStartsClean() {
        enter();
        kill(RED, 200);
        statue(RED);
        flame(BLUE);
        game.accept(new Facts.Location("mini90A", "SKYBLOCK", null, "dungeon", null));
        clear();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (M7)"), GameText.of("Time Elapsed: 5s"))));
        advance(20);
        enter();
        assertTrue(values.get(DONE).isEmpty());
        flame(RED);
        advance(2);
        assertEquals("red", values.get(PRIORITY).orElseThrow());
        assertEquals(1L, values.get(SPAWNING).orElseThrow());
    }

    @Test void iceSprayMarksItsDragon() {
        enter();
        flame(RED);
        flame(BLUE);
        advance(100);
        var red = new SeenEntity(155, SeenEntity.BODY, DragonBoard.TYPE, 27, 14, 59, 16, 8, null, null, 1e9, 200.0);
        var blue = new SeenEntity(156, SeenEntity.BODY, DragonBoard.TYPE, 84, 14, 94, 16, 8, null, null, 1e9, 200.0);
        scan(red, blue);
        advance(4);
        scan(red, blue, new SeenEntity(300, SeenEntity.WORN_BLOCK, "minecraft:packed_ice", 29, 15, 60, 0, 0));
        advance(4);
        for (var row : values.get(CARD).orElseThrow().rows()) assertEquals(row.kind() == RED, row.sprayed());
    }
}
