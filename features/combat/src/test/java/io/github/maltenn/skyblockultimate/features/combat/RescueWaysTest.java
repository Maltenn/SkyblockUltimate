package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The way to the Undercover Agent, on the ways that come with the mod. */
class RescueWaysTest {
    private static final Vec3 DRAGONTAIL = new Vec3(-581.5, 100, -690.5), DRAGONTAIL_BOARD = new Vec3(-581.5, 100, -687.5),
            SCARLETON = new Vec3(-120.5, 92, -751.5), SCARLETON_BOARD = new Vec3(-121.5, 92, -754.5);
    /** Where SkyHanni closes its graph once the briefing is over: guards, or ground that ends the mission. */
    private static final List<Vec3> GUARDS = List.of(new Vec3(6.9, 104, -852), new Vec3(-9.2, 113.1, -882.1),
            new Vec3(-30.9, 113, -884.1), new Vec3(-37.4, 113.1, -888.5));
    private ReplayHarness game;
    private Settings settings;
    private WalkedPaths paths;
    private Subscription learning;
    private Vec3 feet = DRAGONTAIL;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        paths = game.kernel().services().get(WalkedPaths.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        learning = paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void hear(TextPattern pattern) {
        game.accept(new Facts.Chat(GameText.of(pattern.examples().getFirst()), false));
    }

    private void recruit(String side, Vec3 from) {
        feet = from;
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of(side + " Reputation:"))));
        hear(RescuePatterns.RECRUITER);
    }

    private List<Shape> way() {
        return game.services().worldShapes().tagged().stream().filter(g -> "route".equals(g.category()))
                .flatMap(g -> g.shapes().stream()).toList();
    }

    private boolean beam() {
        return game.services().worldShapes().shapes().stream().anyMatch(Shape.Beam.class::isInstance);
    }

    private void assertWay() {
        var way = way();
        assertTrue(way.size() > 2 && way.size() <= 50, "one way " + way.size());
        assertInstanceOf(Shape.Guide.class, way.getFirst());
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()
                || s instanceof Shape.Guide g && g.throughWalls()));
        assertTrue(beam(), "besides the beam");
    }

    /** Follows the line to its end. Returns how near it came to a place SkyHanni closes. */
    private double follow(Vec3 agent) {
        double nearest = Double.MAX_VALUE;
        for (int step = 0; step < 2000 && way().size() > 1; step++) {
            var next = way().get(1) instanceof Shape.Line l ? l.to().add(0, -.6, 0) : feet;
            double away = feet.distanceTo(next);
            feet = away <= 2.8 ? next : feet.add((next.x() - feet.x()) * 2.8 / away, (next.y() - feet.y()) * 2.8 / away,
                    (next.z() - feet.z()) * 2.8 / away);
            for (Vec3 guard : GUARDS) nearest = Math.min(nearest, guard.distanceTo(feet));
            game.ticks(10);
        }
        assertTrue(feet.distanceTo(agent) <= 5, "ended at " + feet);
        assertTrue(beam(), "the beam stays until the briefing");
        return nearest;
    }

    @Test
    void leadsToTheAgentOfBothFactions() {
        for (Vec3 from : List.of(DRAGONTAIL, DRAGONTAIL_BOARD)) {
            recruit("Barbarian", from);
            assertWay();
            assertTrue(follow(RescuePlaces.agent("barbarian").point()) > 15, "clear of the places SkyHanni closes");
            hear(RescuePatterns.LEFT);
        }
        for (Vec3 from : List.of(SCARLETON, SCARLETON_BOARD)) {
            recruit("Mage", from);
            assertWay();
            assertTrue(follow(RescuePlaces.agent("mage").point()) > 15);
            hear(RescuePatterns.LEFT);
        }
    }

    @Test
    void theBriefingAndEveryEndRemoveIt() {
        assertEquals(List.of(), way(), "nothing before the recruiter");
        recruit("Barbarian", DRAGONTAIL);
        assertWay();
        var shown = way();
        game.ticks(40);
        assertEquals(shown, way());
        settings.set(Rescue.AGENT, false);
        assertEquals(List.of(), way());
        game.ticks(20);
        assertEquals(List.of(), way());
        settings.set(Rescue.AGENT, true);
        assertWay();
        settings.set(Rescue.COLOR, "FF123456");
        assertTrue(way().stream().anyMatch(s -> s instanceof Shape.Line l && l.argb() == 0xFF123456));
        hear(RescuePatterns.START);
        assertEquals(List.of(), way());
        game.ticks(20);
        assertEquals(List.of(), way(), "the mission route is as it was");
        hear(RescuePatterns.DONE);
        for (TextPattern end : List.of(RescuePatterns.AFRAID, RescuePatterns.TIMEOUT, RescuePatterns.LEFT, RescuePatterns.DONE)) {
            recruit("Barbarian", DRAGONTAIL);
            assertWay();
            hear(end);
            assertEquals(List.of(), way());
        }
    }

    @Test
    void lateWaysOffAndWarp() {
        learning.close();
        recruit("Mage", SCARLETON);
        var before = new ArrayList<>(game.services().worldShapes().shapes());
        assertEquals(2, before.size(), "beam and label, as before");
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        assertWay();
        learning.close();
        game.ticks(10);
        assertEquals(before, game.services().worldShapes().shapes());
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        assertWay();
        game.warp("mini2B", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        assertEquals(List.of(), way());
        recruit("Mage", SCARLETON);
        assertWay();
        game.warp("mini3C", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        assertEquals(List.of(), way());
    }
}
