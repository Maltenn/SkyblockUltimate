package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.CapsuleAimer.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CapsuleAimerTest {
    private static final Vec3 FEET = new Vec3(0, 64, 0), EYE = FEET.add(0, 1.62, 0);
    private static final SkyblockItem TOOL = new SkyblockItem("CRITTER_CAPSULE", Optional.empty(), "Capsule", List.of(),
            1, Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
            List.of(), Optional.empty(), Map.of());
    /** East, straight ahead. */
    private Look look = new Look(-90, 0);
    private PathHit wall;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.capsule_aim"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(FEET); }
            public Optional<Look> look() { return Optional.of(look); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> ids, int radius) { return List.of(); }
            public Optional<PathHit> pathHit(List<Vec3> points) {
                assertEquals(CapsuleAim.REACH + 1, points.size());
                return Optional.ofNullable(wall);
            }
        });
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_capsule"));
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "safari", null));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void see(SeenEntity... seen) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(seen)));
        game.ticks(2);
    }

    /** A critter whose body the capsule passes through at this distance. */
    private static SeenEntity critter(String name, int along) {
        double y = EYE.y() - new CapsuleAim().drops().get(along);
        return new SeenEntity(along, SeenEntity.NAME_TAG, "\uE087 " + name, along, y + .7, 0, 1, 2);
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test void targetInItsRarityColor() {
        see(critter("SPARKLING Rockmite", 10));
        assertTrue(shapes().isEmpty());
        held.set(TOOL);
        see(critter("SPARKLING Rockmite", 10), critter("Wumpa", 20));
        assertEquals(2, shapes().size());
        var arc = assertInstanceOf(Shape.Arc.class, shapes().getFirst());
        assertEquals(0xFF5555FF, arc.argb());
        assertEquals(9.55, arc.reach(), .3);
        var glow = assertInstanceOf(Shape.Outline.class, shapes().getLast());
        assertEquals(0xFF5555FF, glow.argb());
        assertTrue(glow.filled());
        assertFalse(glow.throughWalls());
        assertEquals("Rockmite", values.get(AIM).orElseThrow());
        assertEquals(9.6, values.get(DISTANCE).orElseThrow(), .3);
        settings.set(TARGET, false);
        game.ticks(2);
        assertEquals(1, shapes().size());
        held.clear();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(AIM).isEmpty());
    }

    @Test void stopsAtTheWallAndMarksTheLanding() {
        held.set(TOOL);
        var path = new CapsuleAim().path(EYE, new Vec3(1, 0, 0));
        wall = new PathHit(6, path.get(6).add(.5, 0, 0), new Vec3(6, 64, 0));
        see(critter("Rockmite", 10));
        assertEquals(6.5, ((Shape.Arc) shapes().getFirst()).reach(), 1e-6);
        var landing = assertInstanceOf(Shape.Outline.class, shapes().getLast());
        assertEquals(Box.block(6, 64, 0), landing.box());
        assertFalse(landing.throughWalls());
        assertTrue(values.get(AIM).isEmpty());
        settings.set(LANDING, false);
        game.ticks(2);
        assertEquals(1, shapes().size());
    }

    @Test void quietWithoutACritterAhead() {
        held.set(TOOL);
        see(critter("Rockmite", 10));
        assertFalse(shapes().isEmpty());
        look = new Look(90, 0);
        game.ticks(2);
        assertTrue(shapes().isEmpty());
        settings.set(PATH, "always");
        game.ticks(2);
        assertEquals(50, ((Shape.Arc) shapes().getFirst()).reach());
        look = new Look(-90, 0);
        settings.set(PATH, "off");
        game.ticks(2);
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        see();
        now = now.plusMillis(700);
        see();
        assertTrue(shapes().isEmpty());
    }

    @Test void learnsFromTheFlyingCapsule() {
        held.set(TOOL);
        var old = new SeenEntity(5, SeenEntity.ITEM_DISPLAY, "CRITTER_CAPSULE", 10, 63, 0, 0, 0);
        see(old);
        for (int i = 0; i < 5; i++) {
            game.kernel().events().post(new ItemUsed(TOOL, EYE, new Vec3(1, 0, 0), now.toEpochMilli()));
            double fall = new CapsuleAim().drops().get(20) - .2;
            now = now.plusMillis(400);
            see(old, new SeenEntity(50 + i, SeenEntity.ITEM_DISPLAY, "CRITTER_CAPSULE",
                    20, EYE.y() - .2 - 1.2 * fall, 0, 0, 0));
            now = now.plusMillis(3000);
            see(old);
        }
        assertEquals("1200,1200,1200,1200,1200", tracker.label("aim").orElseThrow());
        settings.set(PATH, "always");
        game.ticks(2);
        assertTrue(((Shape.Arc) shapes().getFirst()).drops().get(40) > new CapsuleAim().drops().get(40) * 1.1);
    }

    @Test void onlyOnSafari() {
        held.set(TOOL);
        settings.set(PATH, "always");
        see();
        assertFalse(shapes().isEmpty());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertTrue(shapes().isEmpty());
    }
}
