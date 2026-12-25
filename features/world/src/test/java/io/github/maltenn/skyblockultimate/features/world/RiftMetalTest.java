package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftMetal.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RiftMetalTest {
    private static final String AIR = "minecraft:air", DIAMOND = "minecraft:diamond_block";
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
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_metal"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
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
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(METAL_MOVED, events::add);
        game.services().triggers().listen(DEFENSE_BLOCK, events::add);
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

    private void hop() {
        change(1, LivingMetalWatch.LAPIS, AIR);
        change(2, AIR, LivingMetalWatch.LAPIS);
    }

    private List<Shape> shapes() {
        var shapes = game.services().worldShapes().shapes();
        for (Shape shape : shapes) assertFalse(switch (shape) {
            case Shape.Label l -> l.throughWalls();
            case Shape.Line l -> l.throughWalls();
            case Shape.Outline o -> o.throughWalls();
            case Shape.Beam b -> true;
            case Shape.Round r -> false;
            case Shape.Arc ignored -> false;
            case Shape.Lead ignored -> false;
            case Shape.Icon ignored -> false;
            case Shape.Guide ignored -> false;
            case Shape.Quad ignored -> false;
            case Shape.Ghost ignored -> false;
            case Shape.GhostHead ignored -> false;
            case Shape.Slide s -> false;
            case Shape.Bar s -> false;
            case Shape.Tag ignored -> false;
        });
        return shapes;
    }

    private void quiet() {
        assertTrue(watched.isEmpty(), watched.toString());
        assertFalse(game.session().mobs().wanted());
        cleared();
    }

    private void cleared() {
        assertTrue(shapes().isEmpty());
        for (var key : List.of(METAL_MOVES, DEFENSE_DISTANCE, DEFENSE_BLOCKS))
            assertTrue(values.get(key).isEmpty());
    }

    @Test
    void tracksWithoutClicksAndKeepsVisitTotalAfterExpiry() {
        area("Living Cave");
        assertEquals(18, watched.size());
        assertTrue(game.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        hop();
        assertEquals(List.of(new Shape.Slide(Box.block(1, 64, 0), Box.block(2, 64, 0), 0, 400, 0xC055D8F0, false),
                new Shape.Line(new Vec3(1.5, 64.5, .5), new Vec3(2.5, 64.5, .5), 0xC055D8F0, false)), shapes());
        assertEquals(List.of(Map.of("distance", 2.0)), events);
        now = 4000;
        game.ticks(5);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(METAL_MOVES).orElseThrow());
        area("Living Stillness");
        assertEquals(Set.of(LivingMetalWatch.LAPIS), watched);
        assertFalse(game.session().mobs().wanted());
        assertTrue(values.get(METAL_MOVES).isEmpty());
        change(3, AIR, DIAMOND);
        hop();
        assertEquals(2, shapes().size());
        assertTrue(values.get(DEFENSE_BLOCKS).isEmpty());
        settings.set(METAL, false);
        quiet();
    }

    @Test
    void defenseUsesHurtBodyAndAppliesSettingsImmediately() {
        area("Living Cave");
        change(3, AIR, DIAMOND);
        var box = Box.block(3, 64, 0);
        var initial = List.of(new Shape.Outline(box, 0xFF6C8CFF, false, false),
                new Shape.Label(box.center().add(0, .8, 0), "Break", 0xFFFFFFFF, false, false));
        assertEquals(initial, shapes());
        assertEquals(1L, values.get(DEFENSE_BLOCKS).orElseThrow());
        assertEquals(3.0, values.get(DEFENSE_DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("count", 1L)), events);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(3, SeenEntity.BODY, "minecraft:player", 2, 64, 1, 1, 2, "npc", 1L, 5., 20.))));
        assertEquals(new Shape.Line(new Vec3(2, 65, 1), box.center(), 0xC06C8CFF, false), shapes().getLast());
        settings.set(OWNER_LINE, false);
        assertEquals(initial, shapes());
        change(9, AIR, DIAMOND);
        assertEquals(4, shapes().size());
        settings.set(MAX_MARKS, 1L);
        assertEquals(initial, shapes());
        change(3, DIAMOND, AIR);
        assertEquals(9.0, values.get(DEFENSE_DISTANCE).orElseThrow());
        settings.set(RANGE, 6L);
        assertTrue(shapes().isEmpty());
        settings.set(DEFENSE, false);
        assertFalse(game.session().mobs().wanted());
        assertEquals(Set.of(LivingMetalWatch.LAPIS), watched);
    }

    private static final String SPARK = "minecraft:enchanted_hit";
    private final Set<String> types = new HashSet<>();

    private void particles() {
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public Subscription watchSent(Set<String> ids) {
                types.addAll(ids);
                return () -> types.removeAll(ids);
            }
        });
    }

    private void spark(double x, double y) {
        game.kernel().events().post(new ParticleSent(SPARK, new Vec3(x, y, .5), new Vec3(0, 0, 0), 1, false, now));
        game.ticks(1);
    }

    private static SeenEntity mob(int id, double x, double health) {
        return new SeenEntity(id, SeenEntity.BODY, "minecraft:player", x, 64, .5, 1, 2, "npc", 1L, health, 20.);
    }

    private static SeenEntity name(int id, String name) {
        return new SeenEntity(id, SeenEntity.NPC_NAME, name, 0, 64, 0, 0, 0);
    }

    private Set<RenderLimits.Spot> hidden() {
        return game.services().renderLimits().current().local().particles();
    }

    @Test
    void sparksSlideTheBlockAndNameItsRealOwner() {
        particles();
        area("Living Cave");
        assertEquals(Set.of(SPARK), types);
        // The hurt mob nearest to the landing is not the one the block came from.
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(mob(7, 5.5, 5), name(7, "Autocap "),
                mob(8, 2.5, 5), name(8, "Autonull "), mob(9, 3.5, 5), name(9, "Reed"))));
        spark(3.5, 70);
        assertTrue(shapes().isEmpty(), "too far above any mob");
        spark(5.5, 65.5);
        now = 100;
        spark(4.5, 65.5);
        var slide = assertInstanceOf(Shape.Slide.class, shapes().getFirst());
        assertEquals(new Vec3(5, 65.5, 0), slide.from().min());
        assertEquals(new Vec3(4, 65.5, 0), slide.to().min());
        assertEquals(1, hidden().size());
        now = 200;
        change(3, AIR, DIAMOND);
        assertEquals(new Shape.Line(new Vec3(5.5, 65, .5), new Vec3(3.5, 64.5, .5), 0xC06C8CFF, false),
                shapes().getLast());
        assertEquals(3, shapes().size(), "the moving block became the placed one");
        assertEquals(Set.of(new RenderLimits.Spot(new Vec3(3.5, 64.5, .5), 3, Set.of())), hidden());
        spark(3.6, 65);
        assertEquals(3, shapes().size(), "sparks around a placed block start nothing");
        settings.set(HIDE_PARTICLES, false);
        assertTrue(hidden().isEmpty());
        settings.set(HIDE_PARTICLES, true);
        assertEquals(1, hidden().size());
        area("Wyld Woods");
        assertTrue(types.isEmpty());
        assertTrue(hidden().isEmpty());
        quiet();
    }

    @Test
    void aBlockThatNeverLandsFadesOut() {
        particles();
        area("Living Cave");
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(mob(7, 5.5, 5), name(7, "Autocap "))));
        spark(5.5, 65.5);
        assertEquals(1, shapes().size());
        now = 400;
        game.ticks(5);
        quietMarks();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(mob(7, 5.5, 20), name(7, "Autocap "))));
        now = 5000;
        spark(5.5, 65.5);
        quietMarks();
    }

    private void quietMarks() {
        assertTrue(shapes().isEmpty());
        assertTrue(hidden().isEmpty());
    }

    private void both() {
        area("Living Cave");
        hop();
        change(3, AIR, DIAMOND);
        assertEquals(4, shapes().size());
    }

    private void server(String id) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/17/26 " + id), GameText.of("\u23e3 Living Cave"))));
    }

    @Test
    void releasesOnExitServerAndDisable() {
        server("mini1A");
        both();
        area("Wyld Woods");
        hop();
        quiet();
        both();
        int before = releases;
        location("mini2B", "rift");
        server("mini2B");
        assertTrue(releases > before);
        cleared();
        both();
        location("mini3C", "hub");
        area("Living Cave");
        quiet();
        location("mini4D", "the_rift");
        both();
        settings.set(Setting.toggle("world.rift_metal.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
    }

    @Test
    void unavailableHookStaysQuiet() {
        available = false;
        area("Living Cave");
        hop();
        change(3, AIR, DIAMOND);
        quiet();
        assertTrue(events.isEmpty());
    }
}
