package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TeleportMaze.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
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

class TeleportMazeTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { reads++; return Optional.ofNullable(position); }
            public Optional<Look> look() { looks++; return Optional.ofNullable(rotation); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        stopped();
        tab("✦");
        assertEquals(new io.github.maltenn.skyblockultimate.domain.world.MobState.Wide(PADS, 32, 4),
                game.session().mobs().wideReach().orElseThrow());
        scan(List.of(start, end));
        assertEquals("reading", values.get(STATE).orElseThrow());
        scan(List.of(start, end, a, b, c, d));
        assertEquals("exploring", values.get(STATE).orElseThrow());
    }

    private final Pad start = new Pad(-1, 0, 0), end = new Pad(1, 0, 0);
    private final Pad a = new Pad(-6, 0, -6), b = new Pad(6, 0, -6);
    private final Pad c = new Pad(6, 0, 6), d = new Pad(-6, 0, 6);
    private Vec3 position = start.top();
    private Look rotation;
    private int reads;
    private int looks;

    private void tab(String state) {
        game.accept(DungeonsTest.tab("10", 2, 1, 0, "Teleport Maze: [" + state + "] "));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.teleport_" + suffix), events::add);
        return events;
    }

    private void scan(List<Pad> pads) {
        var rows = pads.stream().map(p -> new SeenEntity(0, SeenEntity.BLOCK, "minecraft:end_portal_frame",
                p.x(), p.y(), p.z(), 0, 0, "minecraft:air", null)).toList();
        game.accept(new Facts.Entities("Me", 0, 1, 0, rows));
    }

    private void move(Vec3 point) {
        position = point;
        game.ticks(1);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void stopped() {
        int before = reads;
        game.ticks(6);
        assertEquals(before, reads);
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertTrue(shapes().isEmpty());
        assertSame(Element.EMPTY, content(values));
        for (var key : List.of(LEFT, EXACT, SOURCE, JUMPS, DISTANCE, CANDIDATES))
            assertTrue(values.get(key).isEmpty());
    }

    @Test
    void facingFromTwoArrivalsAndObservedExit() {
        var events = listen("jump");
        var found = listen("found");
        var done = listen("done");
        rotation = new Look(-90, 0);
        move(a.top());
        assertEquals(List.of(Map.of("new_pad", true, "left", 3L)), events);
        assertEquals(1L, values.get(JUMPS).orElseThrow());
        assertEquals(2, shapes().stream().filter(s -> s instanceof Shape.Outline o && !o.filled()).count());
        SafeMarks.words(game, "Used", "Used");
        assertEquals(false, values.get(EXACT).orElseThrow());
        rotation = new Look(180, 0);
        game.ticks(8);
        assertEquals(1, looks);
        move(c.top());
        assertEquals("found", values.get(STATE).orElseThrow());
        assertEquals("look", values.get(SOURCE).orElseThrow());
        assertEquals(12L, values.get(DISTANCE).orElseThrow());
        assertTrue(values.get(EXACT).orElseThrow());
        assertEquals(List.of(Map.of("source", "look", "exact", false)), found);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(SHOW_CENTRE, true);
        for (var shape : shapes()) assertFalse(switch (shape) {
            case Shape.Label l -> l.throughWalls();
            case Shape.Outline o -> o.throughWalls();
            default -> true;
        });
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        assertEquals("look", values.get(SOURCE).orElseThrow());
        settings.set(MARKS, true);
        move(end.top());
        assertEquals("jump", found.getLast().get("source"));
        assertEquals("done", values.get(STATE).orElseThrow());
        tab("✔");
        assertEquals(List.of(Map.of("seconds", 0L, "jumps", 3L)), done);
        stopped();
    }

    @Test
    void walksGapsAndOtherTeleports() {
        for (int i = 1; i <= 10; i++) move(start.top().add(0, 0, i * .3));
        move(a.top());
        move(null);
        move(c.top());
        move(c.top().add(1.3, 0, 0));
        assertEquals(0L, values.get(JUMPS).orElseThrow());
        move(d.top());
        assertEquals(1L, values.get(JUMPS).orElseThrow());
        rotation = new Look(-90, 0);
        game.ticks(4);
        assertEquals(1, looks);
        assertEquals("exploring", values.get(STATE).orElseThrow());
        tab("✖");
        stopped();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void eliminationAndTabCompletion() {
        var done = listen("done");
        settings.set(LOOK_HINT, false);
        move(a.top());
        move(b.top());
        move(c.top());
        assertEquals(0, looks);
        assertEquals("last_pad", values.get(SOURCE).orElseThrow());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        tab("✔");
        assertEquals(1, done.size());
        assertEquals("done", values.get(STATE).orElseThrow());
        stopped();
    }

    @Test
    void theLastJumpSaysSolved() {
        move(a.top());
        move(end.top());
        assertEquals("done", values.get(STATE).orElseThrow());
        assertEquals(DungeonCard.step("Teleport Maze", "", "Solved", Tone.SUCCESS), content(values));
        tab("✔");
        stopped();
    }

    @Test
    void multipleCandidatesAndSettingsRedrawImmediately() {
        var extra = new Pad(0, 0, -6);
        scan(List.of(start, end, a, b, c, d, extra));
        rotation = new Look(-90, 0);
        move(a.top());
        assertEquals("candidates", values.get(STATE).orElseThrow());
        assertEquals(2L, values.get(CANDIDATES).orElseThrow());
        assertTrue(values.get(DISTANCE).isEmpty());
        // One of the two is in this cell: it is the one to take now.
        assertEquals(List.of("Maybe", "Next"), shapes().stream().filter(Shape.Label.class::isInstance)
                .map(s -> ((Shape.Label) s).text()).sorted().toList());
        settings.set(NEXT, false);
        assertEquals(2, shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Maybe")).count());
        settings.set(NEXT, true);
        settings.set(SHOW_USED, false);
        settings.set(LOOK_HINT, false);
        assertTrue(shapes().isEmpty());
        assertEquals("exploring", values.get(STATE).orElseThrow());
        settings.set(LOOK_HINT, true);
        assertEquals("candidates", values.get(STATE).orElseThrow());
        assertEquals(1, looks);
    }

    @Test
    void disablingReleasesEverything() {
        move(a.top());
        settings.set(Setting.toggle("dungeons.teleport_maze.enabled", true), false);
        game.kernel().features().refresh();
        stopped();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void leavingReleasesEverything() {
        move(a.top());
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        stopped();
        assertTrue(values.get(STATE).isEmpty());
    }
}
