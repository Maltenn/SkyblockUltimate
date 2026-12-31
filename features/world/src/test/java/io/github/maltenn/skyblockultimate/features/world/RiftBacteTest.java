package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftBacte.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftBacteTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private final List<Object> lines = new ArrayList<>(), sounds = new ArrayList<>(), titles = new ArrayList<>();
    private final List<Id> events = new ArrayList<>();

    @BeforeEach
    void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_bacte"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules).showNotices();
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void chat(String text) {
                // The settings check after each test pastes nonsense into the imports, and they answer.
                if (!text.contains("in that text")) fail(text);
            }
            @Override public void sound(Alerts.Sound sound) { sounds.add(sound); }
        });
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(lines::add));
        values.observe(Id.of("sbu.alert.title"), v -> v.ifPresent(titles::add));
        for (var id : List.of(UP, NEW, OUT, DOWN)) game.services().triggers().listen(id, m -> events.add(id));
        warp(1);
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void warp(int profile) {
        game.warp("mini1A", "rift", profile == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + profile);
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private SeenEntity body(int id, String variant) {
        return new SeenEntity(id, SeenEntity.BODY, variant.isEmpty() ? "minecraft:slime" : "minecraft:player",
                id, 64, 0, 2, 2, variant, 0L);
    }

    private void read(String name, int id, SeenEntity... extras) {
        var all = new ArrayList<>(List.of(extras));
        if (!name.isEmpty()) {
            all.add(new SeenEntity(99, SeenEntity.NAME_TAG, "﴾ [Lv10] " + name + " 800/1,000❤ ﴿", id, 66, 0, .5, 2));
            all.add(new SeenEntity(id, SeenEntity.MOB, null, id, 64, 0, 2, 2));
            all.add(body(id, ""));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, all));
    }

    private void die(int id) {
        read("", 0, new SeenEntity(id, SeenEntity.DEAD, null, id, 64, 0, 2, 2, "minecraft:slime", 1L));
    }

    private List<Shape> shapes() {
        var all = game.services().worldShapes().shapes();
        for (var s : all) {
            if (s instanceof Shape.Outline o) assertFalse(o.throughWalls());
            else if (s instanceof Shape.Label l) assertFalse(l.throughWalls());
            else fail();
        }
        return all;
    }

    private void fight(int id, int delay) {
        read("", 0);
        for (int i = 1; i <= 5; i++) {
            read("Bacte".substring(0, i), id, body(9, ""));
            assertEquals(i, values.get(PHASE).orElseThrow());
            assertEquals(800, values.get(HEALTH).orElseThrow());
            assertEquals(1000, values.get(HEALTH_MAX).orElseThrow());
            assertEquals(1, values.get(COUNT).orElseThrow());
            assertEquals(9, values.get(TENTACLE_DISTANCE).orElseThrow());
            for (int elapsed = 0; elapsed < delay; elapsed += 200) {
                now += 200;
                read("Bacte".substring(0, i), id, body(9, ""));
            }
        }
        die(id);
        die(id);
        assertTrue(values.get(BacteCard.KEY).isEmpty());
    }

    @Test
    void recordsAndWarpBaseline() {
        area("Colosseum");
        fight(1, 2000);
        assertEquals(List.of("Bacte down · 10s"), lines);
        assertEquals(1, Collections.frequency(events, DOWN));
        assertEquals(1, Collections.frequency(events, NEW));
        fight(2, 1000);
        game.readLines();
        assertEquals("Bacte down · 5s · fastest yet", lines.getLast());
        settings.set(PHASE_LINE, true);
        read("Bac", 3, body(9, ""));
        warp(1);
        events.clear();
        lines.clear();
        area("Colosseum");
        read("Bac", 3, body(9, ""));
        die(3);
        assertTrue(events.isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(sounds.isEmpty());
        assertTrue(values.get(SECONDS).isEmpty());
        assertEquals(2, values.get(KILLS).orElseThrow());
        assertEquals(5., values.get(BEST_SECONDS).orElseThrow());
        warp(2);
        area("Colosseum");
        assertEquals(0, values.get(KILLS).orElseThrow());
        assertTrue(values.get(BEST_SECONDS).isEmpty());
    }

    @Test
    void knockedOutOfTheArenaTheFightGoesOn() {
        area("Colosseum");
        read("", 0);
        read("B", 1);
        now += 1000;
        read("Bac", 1, body(4, ""));
        game.kernel().events().post(new EntityAttacked(4, new Vec3(4, 64, 0), now));
        int marks = shapes().size();
        area("Around Colosseum");
        assertEquals(3, values.get(PHASE).orElseThrow());
        assertEquals(marks, shapes().size(), "the counted hit stays");
        assertTrue(game.session().mobs().wanted());
        now += 1000;
        read("Bacte", 1);
        area("Colosseum");
        read("Bacte", 1);
        now += 1000;
        die(1);
        assertEquals(List.of("Bacte down \u00b7 3s"), lines);
        assertEquals(3., values.get(BEST_SECONDS).orElseThrow());
        read("B", 2);
        area("Village");
        assertTrue(values.get(PHASE).isEmpty());
    }

    @Test
    void damagedRecordAndUnknownStart() {
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("world_rift_bacte")).setLabel("best_ms", "broken");
        area("Colosseum");
        assertTrue(values.get(BEST_SECONDS).isEmpty());
        read("Bacte", 1);
        die(1);
        assertEquals(List.of("Bacte down"), lines);
        assertTrue(values.get(BEST_SECONDS).isEmpty());
        assertEquals(1, values.get(KILLS).orElseThrow());
    }

    @Test
    void nearestSixAndFallbackFloor() {
        area("Colosseum");
        read("Ba", 1, body(16, ""), body(14, ""), body(12, ""), body(10, ""),
                body(8, ""), body(6, ""), body(4, ""));
        assertEquals(7, values.get(COUNT).orElseThrow());
        assertEquals(6, shapes().size());
        var nearest = (Shape.Outline) shapes().getFirst();
        var last = (Shape.Outline) shapes().getLast();
        assertEquals(4., nearest.box().center().x());
        assertEquals(14., last.box().center().x());
        assertNotEquals(nearest.argb(), last.argb());
        now += 200;
        read("", 0, body(4, ""), new SeenEntity(8, SeenEntity.BODY, "minecraft:slime", 8, 68, 0, 2, 2));
        assertEquals(1, values.get(COUNT).orElseThrow());
        assertEquals(1, shapes().size());
    }

    private static SeenEntity flash(int id, String source, long age) {
        return new SeenEntity(id, SeenEntity.HURT, "minecraft:slime", id, 64, 0, 0, 0, source, age);
    }

    @Test
    void hitsOfOtherPlayersCountOnceEach() {
        area("Colosseum");
        read("Bac", 1, body(4, ""));
        read("Bac", 1, body(4, ""), flash(4, "generic", 100));
        // The same flash at the next read, a wall that crushes it, then another player's hit.
        read("Bac", 1, body(4, ""), flash(4, "generic", 100));
        read("Bac", 1, body(4, ""), flash(4, "inWall", 120));
        read("Bac", 1, body(4, ""), flash(4, "generic", 140));
        assertEquals("2/4 hits", shapes().stream().filter(Shape.Label.class::isInstance).map(x -> ((Shape.Label) x).text()).findFirst().orElseThrow());
        area("Village");
        assertFalse(game.session().mobs().hurtsWanted());
    }

    @Test
    void enteringByAttackAndTimeout() {
        area("Colosseum");
        read("Ba", 30, body(4, ""));
        assertTrue(values.get(BacteCard.KEY).isEmpty());
        game.kernel().events().post(new EntityAttacked(30, new Vec3(30, 64, 0), now));
        assertTrue(values.get(BacteCard.KEY).isPresent());
        now += 4900;
        read("", 0);
        assertEquals(2, values.get(PHASE).orElseThrow());
        assertTrue(values.get(HEALTH).isEmpty());
        now += 100;
        game.ticks(5);
        assertTrue(values.get(PHASE).isEmpty());
        assertTrue(values.get(BacteCard.KEY).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void spectatorAndDemand() {
        area("Village");
        assertFalse(game.session().mobs().wanted());
        area("Around Colosseum");
        assertEquals(Set.of("minecraft:slime"), game.session().mobs().watchedBodies());
        read("", 0);
        read("Bacte", 30, body(4, ""));
        assertTrue(values.get(BacteCard.KEY).isEmpty());
        assertTrue(shapes().isEmpty());
        die(30);
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
        area("Village");
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertFalse(game.session().mobs().wanted());
        chat(BactePatterns.ZONE.examples().getFirst());
        assertEquals(List.of(OUT), events);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void settings() {
        area("Colosseum");
        read("Bac", 1, body(4, ""), body(6, ""), body(5, "npc"));
        assertEquals(2, shapes().size());
        settings.set(MAX_MARKS, 1L);
        assertEquals(1, shapes().size());
        game.kernel().events().post(new EntityAttacked(4, new Vec3(4, 64, 0), now));
        assertEquals(2, shapes().size());
        settings.set(HITS, false);
        assertEquals(1, shapes().size());
        settings.set(TENTACLES, false);
        assertTrue(shapes().isEmpty());
        settings.set(CARD, false);
        assertTrue(values.get(BacteCard.KEY).isEmpty());
        now += 200;
        read("Bac", 1, body(5, "npc"), body(8, "npc"));
        assertTrue(shapes().isEmpty(), "Blobbercysts have their own marks");
        settings.set(PHASE_LINE, true);
        chat("Bac is growing into Bact!");
        assertEquals(List.of("Phase 4/5"), lines);
        settings.set(PHASE_LINE, false);
        settings.set(KILL_LINE, false);
        read("Bacte", 1);
        die(1);
        assertEquals(1, lines.size());
        assertEquals(1, values.get(KILLS).orElseThrow());
        assertTrue(values.get(BEST_SECONDS).isEmpty());
        settings.set(Setting.toggle("world.rift_bacte.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(KILLS).isEmpty());
    }

    @Test
    void arenaWarning() {
        area("Colosseum");
        read("", 0);
        game.ticks(5);
        now = 1000;
        chat(BactePatterns.ZONE.examples().getFirst());
        assertEquals(List.of("Back to the arena · 2.8s"), titles);
        assertEquals(2, shapes().size());
        settings.set(WAY_BACK, false);
        assertTrue(shapes().isEmpty());
        now += 250;
        chat(BactePatterns.ZONE.examples().getLast());
        assertEquals(2, sounds.size());
        assertEquals(List.of(OUT), events);
        now += 1500;
        game.ticks(5);
        assertTrue(values.get(ARENA_SECONDS).isEmpty());
        settings.set(SOUND, false);
        chat(BactePatterns.ZONE.examples().getFirst());
        assertEquals(2, sounds.size());
        settings.set(KILL_ZONE, false);
        titles.clear();
        chat(BactePatterns.ZONE.examples().getLast());
        assertTrue(titles.isEmpty());
    }
}
