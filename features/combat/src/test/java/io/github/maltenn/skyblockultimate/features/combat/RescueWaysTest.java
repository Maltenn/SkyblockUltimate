package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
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

    /** From the player over every stop that is left, as a trail on the ground. */
    private void assertStops() {
        var values = game.kernel().services().get(Values.class);
        var stops = RescueRoutes.parse(settings.get(Rescue.LEARNED)).get(values.get(Rescue.FACTION).orElseThrow() + "_"
                + values.get(Rescue.TIER).orElseThrow(), settings.get(Rescue.BUNDLED), settings.get(Rescue.LAYOUT)).stops();
        var way = way();
        var next = stops.get((int) stop() - 1).add(.5, 0, .5);
        assertEquals(0, assertInstanceOf(Shape.Guide.class, way.getFirst()).to().add(0, -.6, 0).distanceTo(next), 1e-6);
        assertEquals(Math.min(48, stops.size() - stop() + 1), way.stream().filter(s -> s instanceof Shape.Line l
                && l.ground() != WalkedPaths.Ground.LEAP).count() + 1);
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
        assertEquals(List.of(), way(), "no tier, no route, nothing to lead to");
        hear(RescuePatterns.DONE);
        for (TextPattern end : List.of(RescuePatterns.AFRAID, RescuePatterns.TIMEOUT, RescuePatterns.LEFT, RescuePatterns.DONE)) {
            recruit("Barbarian", DRAGONTAIL);
            assertWay();
            hear(end);
            assertEquals(List.of(), way());
        }
    }

    private void tier(String side, String letter) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Rescue"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(7, "minecraft:paper", null, 1, GameText.of(letter + " Rescue Mission"), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    /** At the agent, just briefed. */
    private void brief(String side, String letter) {
        recruit(side, RescuePlaces.agent(side.toLowerCase(java.util.Locale.ROOT)).point());
        tier(side, letter);
        hear(RescuePatterns.START);
    }

    private long stop() {
        return game.kernel().services().get(Values.class).get(Rescue.STOP).orElse(0L);
    }

    private Vec3 start() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance)
                .map(s -> ((Shape.Beam) s).base()).findFirst().orElseThrow();
    }

    /** Walks the line until the route takes over. Returns how near it came to a guard place. */
    private double toStart() {
        double nearest = 999;
        for (int step = 0; step < 2000 && stop() == 1; step++) {
            // The last blocks have no line of their own: the beam stands there.
            assertTrue(way().size() > 1 || feet.distanceTo(start()) < 4, "lost at " + feet);
            var next = way().size() > 1 ? ((Shape.Line) way().get(1)).to().add(0, -.6, 0) : start();
            double away = feet.distanceTo(next);
            feet = away <= 1.4 ? next : feet.add((next.x() - feet.x()) * 1.4 / away, (next.y() - feet.y()) * 1.4 / away,
                    (next.z() - feet.z()) * 1.4 / away);
            for (Vec3 guard : GUARDS) nearest = Math.min(nearest, guard.distanceTo(feet));
            for (var guard : RescuePlaces.guards("barbarian")) nearest = Math.min(nearest, guard.middle().distanceTo(feet));
            game.ticks(10);
        }
        return nearest;
    }

    /** The length, and how near the way comes to a guard place. */
    private double[] measure(WalkedPaths.Route route) {
        double length = 0, nearest = 999;
        for (int i = 1; i < route.points().size(); i++) {
            Vec3 a = route.points().get(i - 1), b = route.points().get(i);
            length += a.distanceTo(b);
            for (int s = 0; s <= 40; s++) {
                Vec3 p = a.add((b.x() - a.x()) * s / 40, (b.y() - a.y()) * s / 40, (b.z() - a.z()) * s / 40);
                for (Vec3 guard : GUARDS) nearest = Math.min(nearest, guard.distanceTo(p));
            }
        }
        return new double[] {length, nearest};
    }

    /** Faction, tier, layout, blocks to the first stop on the ways of the mod, and the stop the guide goes on from. */
    @Test
    void leadsToTheStartOfEachReadyMadeRoute() {
        int through = 0;
        for (String row : List.of("Barbarian Ⓓ 1 84 2", "Barbarian Ⓒ 1 133 2", "Barbarian Ⓑ 1 166 4", "Barbarian Ⓐ 1 151 2",
                "Barbarian Ⓢ 1 166 7", "Barbarian Ⓢ 2 234 5", "Mage Ⓓ 1 31 2", "Mage Ⓒ 1 152 2", "Mage Ⓑ 1 57 2", "Mage Ⓐ 1 57 2")) {
            var parts = row.split(" ");
            settings.set(Rescue.LAYOUT, parts[2]);
            brief(parts[0], parts[1]);
            assertWay();
            var free = paths.trail();
            double[] straight = measure(free.to(feet, start()));
            var trail = paths.trail();
            trail.avoid(RescuePlaces.guards(parts[0].toLowerCase(java.util.Locale.ROOT)));
            double[] round = measure(trail.to(feet, start()));
            if (straight[1] < 3) through++;
            assertEquals(Double.parseDouble(parts[3]), round[0], 1, row);
            assertTrue(round[1] > 3, row + " passes at " + round[1]);
            assertTrue(toStart() > 3, row);
            assertEquals(Long.parseLong(parts[4]), stop(), row);
            assertStops();
            assertFalse(beam());
            hear(RescuePatterns.LEFT);
        }
        assertEquals(4, through, "so many would lead through a guard place without avoiding it");
    }

    @Test
    void afterACaptureItLeadsBackAndEveryEndRemovesIt() {
        brief("Barbarian", "Ⓒ");
        assertWay();
        var shown = way();
        game.ticks(40);
        assertEquals(shown, way(), "standing still");
        settings.set(Rescue.ROUTE, false);
        assertEquals(List.of(), way());
        settings.set(Rescue.ROUTE, true);
        settings.set(Rescue.AGENT, false);
        assertWay();
        settings.set(Rescue.AGENT, true);
        settings.set(Rescue.COLOR, "FF123456");
        assertTrue(way().stream().anyMatch(s -> s instanceof Shape.Line l && l.argb() == 0xFF123456));
        toStart();
        assertEquals(2, stop());
        assertStops();
        hear(RescuePatterns.CAUGHT);
        feet = RescuePlaces.agent("barbarian").point();
        game.ticks(20);
        assertWay();
        assertTrue(toStart() > 3);
        assertStops();
        // Caught in the middle of a guard place: out of it, then as before.
        hear(RescuePatterns.CAUGHT);
        feet = GUARDS.get(0).add(1, 0, 1.5);
        game.ticks(20);
        assertWay();
        for (int i = 0; i < 200 && stop() == 1; i++) {
            feet = way().size() > 1 && way().get(1) instanceof Shape.Line l ? l.to().add(0, -.6, 0) : start();
            game.ticks(10);
        }
        assertEquals(2, stop(), "" + feet);
        for (TextPattern end : List.of(RescuePatterns.AFRAID, RescuePatterns.TIMEOUT, RescuePatterns.LEFT, RescuePatterns.DONE)) {
            brief("Barbarian", "Ⓒ");
            assertWay();
            hear(end);
            assertEquals(List.of(), way());
        }
    }

    @Test
    void aLearnedRouteHasItsOwnStart() {
        settings.set(Rescue.LEARNED, "barbarian_C=-15,93,-845;-14,93,-840;-10,93,-835;-5,93,-830");
        brief("Barbarian", "Ⓒ");
        assertStops();
        settings.set(Rescue.LEARNED, "barbarian_C=-44,114,-873;-45,114,-884;-56,114,-885;-60,114,-890");
        assertTrue(way().size() > 2);
        assertFalse(beam(), "as before");
        settings.set(Rescue.LEARNED, "");
        settings.set(Rescue.BUNDLED, false);
        assertEquals(List.of(), way(), "without a route there is nothing to lead to");
    }

    @Test
    void theWayToTheStartLoadsLateAndEndsWithAWarp() {
        learning.close();
        brief("Mage", "Ⓓ");
        var before = new ArrayList<>(game.services().worldShapes().shapes());
        assertEquals(List.of(), way(), "walked paths off: as before");
        assertTrue(beam());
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
        brief("Mage", "Ⓓ");
        assertWay();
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

    @Test
    void theWayToTheAgentWaitsForALineAskedFor() {
        var asked = new AskedWays(game);
        game.warp("mini2B", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        recruit("Barbarian", DRAGONTAIL);
        assertWay();
        var values = game.kernel().services().get(Values.class);
        var guide = new AskedLine(game);
        guide.set(false);
        assertWay();
        var card = values.get(Rescue.CARD);
        guide.set(true);
        assertEquals(List.of(), way(), "at once");
        assertTrue(beam());
        assertEquals(card, values.get(Rescue.CARD));
        int before = asked.count;
        feet = SCARLETON;
        game.ticks(40);
        assertEquals(before, asked.count, "no way that is not drawn");
        assertEquals(List.of(), way());
        guide.set(false);
        assertWay();
        assertTrue(((Shape.Guide) way().getFirst()).to().distanceTo(feet) < 8, "from where the player is now");

        guide.set(true);
        game.warp("mini3C", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        guide.set(false);
        assertEquals(List.of(), way(), "a warp ends the mission");
        guide.set(true);
        recruit("Barbarian", DRAGONTAIL);
        assertEquals(List.of(), way(), "set before the mission");
        assertTrue(beam());
        guide.close();
        assertWay();
    }

    @Test
    void theWayToTheStartGoesBeforeALineAskedFor() {
        var guide = new AskedLine(game);
        guide.set(true);
        brief("Barbarian", "Ⓒ");
        assertWay();
        assertTrue(toStart() > 3, "around the guard places");
        assertEquals(2, stop());
    }

    /** Some blocks aside there can be no way for a moment. A line that knows no guard places does not come back for it. */
    @Test
    void aGapInTheWayAroundTheGuardsBringsNoOtherLine() {
        var guide = new AskedLine(game);
        guide.set(true);
        brief("Barbarian", "Ⓐ");
        assertWay();
        int gaps = 0;
        while (stop() == 1 && way().size() > 1) {
            Vec3 on = feet = ((Shape.Line) way().get(1)).to().add(0, -.6, 0);
            game.ticks(10);
            if (stop() != 1 || way().size() < 2) break;
            feet = on.add(7, 0, 0);
            game.ticks(10);
            if (stop() == 1 && way().isEmpty()) {
                gaps++;
                assertFalse(guide.leads(), "at " + feet);
                // Longer than that, and it is no gap any more.
                game.ticks(40);
                assertTrue(guide.leads());
            }
            feet = on;
            game.ticks(20);
            assertFalse(guide.leads(), "the way is back at " + feet);
        }
        assertTrue(gaps > 0, "no gap on this way: take another route for this test");
    }
}
