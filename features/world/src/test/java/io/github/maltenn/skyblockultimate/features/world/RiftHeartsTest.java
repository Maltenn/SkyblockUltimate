package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftHeartsTest {
    private static final Vec3 FEET = new Vec3(0, 64, 0), NONE = new Vec3(0, 0, 0);
    private ReplayHarness game;
    private int watches;
    private long now = 1_000_000;
    private boolean wall;
    private double hiddenWithin;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_hearts"))).toList()))
                        .toArray(ModuleDescriptor[]::new));
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public boolean sentAvailable() { return true; }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of(RiftHearts.EFFECT), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(FEET); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public Optional<PathHit> pathHit(List<Vec3> points) {
                double metres = points.getFirst().distanceTo(points.getLast());
                return wall || metres < hiddenWithin ? Optional.of(new PathHit(0, FEET, FEET)) : Optional.empty();
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "rift", null));
        area("Stillgore Château");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void heart(double x, int count, float speed) {
        game.kernel().events().post(new ParticleSent(RiftHearts.EFFECT, FEET.add(x, 0, 0), NONE, count, speed, false, now));
    }

    private List<Shape> marks() {
        game.ticks(2);
        return game.services().worldShapes().shapes();
    }

    @Test
    void marksHeartsInSightAndForgetsThemWhenTheyAreGone() {
        heart(4, 3, 0);
        heart(9, 3, 0);
        heart(4.1, 3, 0);
        assertEquals(2, marks().size());
        assertEquals(2L, game.session().values().get(RiftHearts.VISIBLE).orElseThrow());
        assertFalse(((Shape.Outline) marks().getFirst()).throughWalls());
        now += 301;
        assertEquals(List.of(), marks());
        assertTrue(game.session().values().get(RiftHearts.VISIBLE).isEmpty());
    }

    @Test
    void otherHeartsFarOnesAndThoseBehindWallsStayUnmarked() {
        heart(4, 1, 0);
        heart(5, 3, 0.1f);
        heart(40, 3, 0);
        assertEquals(List.of(), marks());
        wall = true;
        heart(4, 3, 0);
        assertEquals(List.of(), marks());
    }

    @Test
    void hiddenHeartsTakeNoPlaceOfOneInSight() {
        hiddenWithin = 12;
        for (int x = 1; x <= 9; x++) heart(x, 3, 0);
        heart(15, 3, 0);
        assertEquals(1, marks().size());
    }

    @Test
    void readsOnlyInTheChateauAndAgainAfterAWarp() {
        assertEquals(1, watches);
        heart(4, 3, 0);
        assertEquals(1, marks().size());
        area("Dreadfarm");
        assertEquals(0, watches);
        assertEquals(List.of(), marks());
        area("Oubliette");
        assertEquals(1, watches);
        game.warp("mini2B", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        assertEquals(0, watches);
    }
}
