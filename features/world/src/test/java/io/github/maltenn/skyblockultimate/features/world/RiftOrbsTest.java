package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftOrbsTest {
    private static final Vec3 FEET = new Vec3(0, 64, 0);
    private ReplayHarness game;
    private int watches, seen, rays;
    private long now;
    private boolean wall, sight = true, hook = true;
    private Map<String, ?> fields;
    private List<Vec3> ray;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(RiftOrbs.MARK, "name");
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return hook; }
            public Subscription watchSent(Set<String> ids) {
                if (!ids.contains(OrbSignals.EFFECT)) return () -> {};
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(FEET); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return sight; }
            public Optional<PathHit> pathHit(List<Vec3> points) {
                rays++;
                ray = points;
                return wall ? Optional.of(new PathHit(0, FEET, FEET)) : Optional.empty();
            }
        });
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().equals("world.rift_orb_seen")) {
                seen++;
                fields = data;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void enter(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void orbs(int... offsets) {
        for (int i = 0; i < 500; i += 13) {
            for (int x : offsets) game.kernel().events().post(new ParticleSent(OrbSignals.EFFECT,
                    FEET.add(x, -1, 0), FEET, 20, true, now + i));
        }
        now += 500;
        game.ticks(2);
    }

    private void empty() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.session().values().get(RiftOrbs.VISIBLE).isEmpty());
        assertTrue(game.session().values().get(RiftOrbs.NEAREST).isEmpty());
    }

    @Test
    void onlyInSight() {
        enter("rift");
        wall = true;
        orbs(4);
        empty();
        assertEquals(0, seen);
        assertEquals(List.of(FEET.add(0, 1.62, 0), FEET.add(4, 0, 0)), ray);
        wall = false;
        game.ticks(2);
        assertEquals(1L, game.session().values().get(RiftOrbs.VISIBLE).orElseThrow());
        assertEquals(4., game.session().values().get(RiftOrbs.NEAREST).orElseThrow());
        assertEquals(Map.of("x", 4., "y", 64., "z", 0., "distance", 4.), fields);
        var shapes = game.services().worldShapes().shapes();
        var box = assertInstanceOf(Shape.Outline.class, shapes.getFirst());
        assertFalse(box.throughWalls());
        assertFalse(box.filled());
        var label = assertInstanceOf(Shape.Label.class, shapes.getLast());
        assertFalse(label.throughWalls());
        assertTrue(label.showDistance());
        assertEquals("Motes", label.text());
        wall = true;
        game.ticks(2);
        empty();
        wall = false;
        game.ticks(4);
        assertEquals(1, seen);
        game.accept(new Facts.Chat(GameText.of("ORB! Picked up +10 Motes!"), false));
        empty();
    }

    @Test
    void unavailableAndRayLimit() {
        enter("rift");
        game.kernel().settings().set(RiftOrbs.HIDE_PARTICLES, true);
        sight = false;
        orbs(36, 32, 28, 24, 20, 16, 12, 8, 4, 0);
        empty();
        assertEquals(0, seen);
        assertEquals(0, rays);
        sight = true;
        game.ticks(2);
        assertEquals(8, rays);
        assertEquals(8, seen);
        assertEquals(28., ray.getLast().x());
        assertTrue(filtered(28));
        assertFalse(filtered(32), "the ninth candidate did not get a visibility check");
        assertFalse(filtered(36), "outside the mark range");
        sight = false;
        game.ticks(2);
        empty();
    }

    @Test
    void settingsAndMotion() {
        enter("the_rift");
        var settings = game.kernel().services().get(Settings.class);
        settings.set(RiftOrbs.RANGE, 8L);
        orbs(10);
        empty();
        assertEquals(0, seen);
        settings.set(RiftOrbs.RANGE, 48L);
        settings.set(RiftOrbs.SIZE, 2.);
        settings.set(RiftOrbs.FILLED, true);
        settings.set(RiftOrbs.MARK, "outline");
        game.ticks(2);
        var shapes = game.services().worldShapes().shapes();
        assertEquals(1, shapes.size());
        var box = assertInstanceOf(Shape.Outline.class, shapes.getFirst());
        assertTrue(box.filled());
        assertEquals(FEET.add(9, -1, -1), box.box().min());
        orbs(11);
        var slide = assertInstanceOf(Shape.Slide.class, game.services().worldShapes().shapes().getFirst());
        assertEquals(box.box(), slide.from());
        assertEquals(FEET.add(11, 0, 0), slide.to().center());
        assertEquals(100, slide.millis());
        assertEquals(1, seen);
    }

    private boolean filtered(int x) {
        var spots = game.services().renderLimits().current().local().particles();
        return spots.stream().anyMatch(s -> s.types().equals(Set.of(OrbSignals.EFFECT))
                && s.center().distanceTo(FEET.add(x, -1, 0)) <= s.radius());
    }

    @Test
    void filterFollowsOnlyVisibleMarksAndLeavesPacketDetectionLive() {
        enter("rift");
        var settings = game.kernel().settings();
        orbs(4, 12);
        assertFalse(filtered(4));
        settings.set(RiftOrbs.HIDE_PARTICLES, true);
        assertTrue(filtered(4) && filtered(12));
        settings.set(RiftOrbs.RANGE, 8L);
        game.ticks(2);
        assertFalse(filtered(12));
        orbs(5, 12);
        assertTrue(filtered(5));
        assertFalse(filtered(4));
        assertFalse(filtered(12));
        assertEquals(2, seen);
        wall = true;
        game.ticks(2);
        assertFalse(filtered(5));
        wall = false;
        game.ticks(2);
        assertTrue(filtered(5));
        settings.set(RiftOrbs.HIDE_PARTICLES, false);
        assertFalse(filtered(5));
        settings.set(RiftOrbs.HIDE_PARTICLES, true);
        game.accept(new Facts.Chat(GameText.of("ORB! Picked up +10 Motes!"), false));
        assertFalse(filtered(5));
        orbs(-5);
        assertTrue(filtered(-5));
        now += 300;
        game.ticks(2);
        assertFalse(filtered(-5));
        orbs(-5);
        assertTrue(filtered(-5));
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(game.services().renderLimits().current().local().particles().isEmpty());
    }

    @Test
    void scopeAndWarp() {
        enter("hub");
        assertEquals(0, watches);
        enter("rift");
        orbs(4);
        assertEquals(1, seen);
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001").ticks(2);
        empty();
        assertEquals(1, watches);
        orbs(4);
        assertEquals(2, seen);
        game.warp("mini3C", "hub", "Apple", "00000000-0000-0000-0000-000000000001").ticks(2);
        empty();
        assertEquals(0, watches);
    }

    @Test
    void hookAndSwitch() {
        enter("rift");
        orbs(4);
        hook = false;
        game.ticks(2);
        empty();
        assertEquals(0, watches);
        hook = true;
        game.ticks(2);
        assertEquals(1, watches);
        empty();
        orbs(4);
        game.kernel().services().get(Settings.class).set(Setting.toggle("world.rift_orbs.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, watches);
        empty();
    }
}
