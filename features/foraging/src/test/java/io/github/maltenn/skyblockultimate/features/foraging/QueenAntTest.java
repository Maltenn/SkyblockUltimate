package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.QueenAnt.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QueenAntTest {
    private static final ValueKey<String> MESSAGE = ValueKey.of("sbu.alert.line", String.class);
    private static final String HILL = "You destroyed an anthill, angering the ants inside!";
    private final Map<Id, List<Map<String, Object>>> events = new HashMap<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private int x;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("foraging.queen_ant"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(x, 64, 0)); }
            public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        for (Id id : List.of(DESTROYED, FOUND, MISSED, KILLED, LOST)) {
            events.put(id, new ArrayList<>());
            game.services().triggers().listen(id, events.get(id)::add);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "foraging_3");
        scan();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
    }

    private SeenEntity body(int id, int at) {
        return new SeenEntity(id, SeenEntity.MOB, "", at, 64, 0, .6, 2);
    }

    private SeenEntity tag(int id, int at) {
        return new SeenEntity(id + 100, SeenEntity.NAME_TAG, "[Lv90] Queen Ant 1,000/2,000❤", at, 66, 0, .5, 1);
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(rows)));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void spawn() {
        chat(HILL);
        scan(body(1, 4), tag(1, 4));
    }

    private void cleared() {
        assertTrue(shapes().isEmpty());
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertTrue(values.get(BEARING).isEmpty());
        assertTrue(values.get(HEALTH).isEmpty());
    }

    @Test
    void findsOnlyTheNewQueenAndFollowsHer() {
        scan(body(1, 1), tag(1, 1));
        chat(HILL);
        now = 356;
        scan(body(1, 1), tag(1, 1), body(2, 4), tag(2, 4));
        assertEquals(List.of("title Queen Ant! · 4 m ←", "sound MOB"), game.alerts());
        assertTrue(values.get(MESSAGE).isEmpty(), "the notice says where");
        assertEquals(List.of(Map.of("distance", 4L, "seconds_after", .4, "health", 1000L)), events.get(FOUND));
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals(1L, values.get(QUEENS).orElseThrow());
        assertEquals(1L, values.get(ANTHILLS).orElseThrow());
        assertEquals(1000L, values.get(HEALTH).orElseThrow());
        assertEquals(3, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(new Shape.Label(new Vec3(4, 66.6, 0), "Queen Ant · 1k/2k", 0xFFF7768E, false, true),
                shapes().get(1));
        assertEquals(new Shape.Line(new Vec3(0, 65.62, 0), new Vec3(4, 65, 0), 0xFFF7768E, false),
                shapes().getLast());
        x = 10;
        scan(body(2, 3), tag(2, 3));
        assertEquals("7 m →", values.get(BEARING).orElseThrow());
        assertEquals(7L, values.get(DISTANCE).orElseThrow());
        assertEquals(10, assertInstanceOf(Shape.Line.class, shapes().getLast()).from().x());
    }

    @Test
    void standaloneTagDoesNotSpawnAndMissingHealthIsOmitted() {
        chat(HILL);
        scan(tag(1, 4));
        cleared();
        scan(body(1, 4), new SeenEntity(101, SeenEntity.NAME_TAG, "[Lv90] Queen Ant", 4, 66, 0, .5, 1));
        assertEquals(List.of(Map.of("distance", 4L, "seconds_after", 0.0)), events.get(FOUND));
        assertTrue(values.get(HEALTH).isEmpty());
        assertEquals("Queen Ant", assertInstanceOf(Shape.Label.class, shapes().get(1)).text());
    }

    @Test
    void lateQueenMissesOnce() {
        chat(HILL);
        now = 3001;
        scan(body(1, 4), tag(1, 4));
        game.ticks(10);
        cleared();
        assertEquals(List.of(Map.of()), events.get(MISSED));
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(MESSAGE).isEmpty());
    }

    @Test
    void farQueenAndQuietReadsTimeOut() {
        settings.set(MISSED_LINE, true);
        settings.set(SEARCH_SECONDS, 1L);
        chat(HILL);
        scan(body(1, 11), tag(1, 11));
        now = 1001;
        game.ticks(10);
        cleared();
        assertEquals(List.of(Map.of()), events.get(MISSED));
        assertEquals("No Queen Ant", values.get(MESSAGE).orElseThrow());
    }

    @Test
    void settingsRedrawImmediately() {
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        settings.set(DIRECTION, false);
        spawn();
        assertTrue(game.alerts().isEmpty());
        assertEquals("Queen Ant!", values.get(MESSAGE).orElseThrow());
        settings.set(OUTLINE, false);
        assertEquals(2, shapes().size());
        assertInstanceOf(Shape.Label.class, shapes().getFirst());
        settings.set(LABEL, false);
        assertEquals(1, shapes().size());
        assertInstanceOf(Shape.Line.class, shapes().getFirst());
        settings.set(LINE, false);
        assertTrue(shapes().isEmpty());
        settings.set(OUTLINE, true);
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
    }

    @Test
    void deathEndsTracking() {
        spawn();
        now = 1500;
        scan(new SeenEntity(1, SeenEntity.DEAD, "", 4, 64, 0, 0, 0));
        cleared();
        assertEquals(List.of(Map.of("seconds", 1L)), events.get(KILLED));
        assertTrue(events.get(LOST).isEmpty());
    }

    @Test
    void flickerRecoversThenTwoSecondsMissingLosesHer() {
        spawn();
        now = 400;
        scan();
        assertTrue(values.get(ACTIVE).orElseThrow());
        now = 600;
        scan(body(1, 5), tag(1, 5));
        now = 2599;
        scan();
        assertTrue(values.get(ACTIVE).orElseThrow());
        now++;
        scan();
        cleared();
        assertEquals(List.of(Map.of()), events.get(LOST));
    }

    @Test
    void anchoredToTheBreakThenLimitedByCurrentDistance() {
        settings.set(RANGE, 5L);
        chat(HILL);
        x = 15;
        scan(body(1, 4), tag(1, 4));
        assertEquals(11L, values.get(DISTANCE).orElseThrow());
        x = 20;
        scan(body(1, 4), tag(1, 4));
        cleared();
        assertEquals(List.of(Map.of()), events.get(LOST));
    }

    @Test
    void gatesAndExtraAnthills() {
        chat("[MVP+] Someone: " + HILL);
        for (String island : List.of("hub", "foraging_2")) {
            location("mini1A", island);
            spawn();
        }
        assertTrue(events.get(DESTROYED).isEmpty());
        assertTrue(game.alerts().isEmpty());
        location("mini2B", "torrhus_canyon");
        scan();
        spawn();
        chat(HILL);
        assertEquals(2L, values.get(ANTHILLS).orElseThrow());
        assertEquals(1L, values.get(QUEENS).orElseThrow());
        assertEquals(2, events.get(DESTROYED).size());
        location("mini2B", "hub");
        assertTrue(shapes().isEmpty());
    }

    @Test
    void serverChangeClearsTrackingAndPendingSearch() {
        spawn();
        location("mini2B", "foraging_3");
        cleared();
        chat(HILL);
        location("mini3C", "foraging_3");
        scan(body(2, 4), tag(2, 4));
        cleared();
        assertEquals(1, events.get(FOUND).size());
    }
}
