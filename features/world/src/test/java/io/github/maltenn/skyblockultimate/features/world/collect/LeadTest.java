package io.github.maltenn.skyblockultimate.features.world.collect;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Made-up places and ways. The target rule alone. */
class LeadTest {
    private static final Vec3 A = new Vec3(0, 70, 20), B = new Vec3(30, 70, 0), C = new Vec3(200, 70, 0);
    /** What is left of the way to a place: its corners. */
    private final Map<Vec3, List<Vec3>> ways = new HashMap<>();
    private final Map<Vec3, Route> given = new HashMap<>();
    private Settings settings;
    private int searches;
    /** The round that is ready, or null while it is worked on. */
    private List<Integer> plan;
    private final List<List<Vec3>> asked = new ArrayList<>();
    private List<Integer> followed;
    /** What is ready after the next question, instead of {@link #plan}. */
    private List<Integer> later;

    private final WalkedPaths paths = new WalkedPaths() {
        @Override public Subscription learn(Id owner) { return () -> { }; }
        @Override public Subscription mapped(Id owner) { return () -> { }; }
        @Override public boolean here() { return true; }
        @Override public long known() { return 0; }
        @Override public boolean forget() { return false; }
        @Override public Round round() {
            return new Round() {
                @Override public void over(List<Vec3> places, List<Integer> before) {
                    asked.add(places);
                    followed = before;
                    if (later != null) plan = later;
                    later = null;
                }
                @Override public List<Integer> from(Vec3 feet) { return plan; }
            };
        }
        @Override public Trail trail() {
            return new Trail() {
                @Override public Route to(Vec3 feet, Vec3 target) {
                    searches++;
                    var points = ways.getOrDefault(target, List.of());
                    if (points.isEmpty()) return Route.NONE;
                    Route old = given.get(target);
                    if (old == null || !old.points().equals(points)) given.put(target, new Route(points, true, target));
                    return given.get(target);
                }
                @Override public Route to(Vec3 feet, double x, double z) { throw new AssertionError(); }
            };
        }
    };

    @BeforeEach
    void start(@TempDir Path folder) {
        settings = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor[0]).kernel().settings();
    }

    private Lead<Vec3> lead(boolean skips) { return new Lead<>(paths, settings, p -> p, Vec3::distanceTo, skips); }

    private static Vec3 step(Lead<Vec3> lead, Vec3 feet, List<Vec3> missing) {
        Vec3 target = lead.choose(feet, missing, true);
        lead.follow(feet, true);
        return target;
    }

    @Test
    void withoutAWayTheNearestIsTaken() {
        var lead = lead(false);
        var all = List.of(A, B);
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all));
        assertEquals(B, step(lead, new Vec3(20, 70, 0), all));
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all));
        assertFalse(lead.held());
        assertEquals(A, lead.choose(new Vec3(20, 70, 0), all, false), "kept when asked to");
        assertNull(step(lead, A, List.of()));
    }

    /** Another line leads for a while. */
    @Test
    void aPauseAsksForNothingAndKeepsTheRound() {
        var lead = lead(true);
        var all = List.of(A, B, C);
        Vec3 start = new Vec3(0, 70, 0);
        for (Vec3 each : all) ways.put(each, List.of(start, each));
        plan = List.of(2, 0, 1);
        step(lead, start, all);
        assertEquals(C, step(lead, start, all));
        assertEquals(List.of(C, A, B), lead.round());
        int rounds = asked.size(), before = searches;
        assertEquals(A, lead.pause(start, all), "the nearest, for the marks");
        // Standing at a place and leaving it is no visit in vain.
        assertEquals(B, lead.pause(B, all));
        assertTrue(lead.follow(B, true).isEmpty());
        assertFalse(lead.news() || lead.held());
        assertEquals(A, lead.pause(start, all));
        assertEquals(before, searches);
        assertEquals(C, step(lead, start, all));
        assertEquals(List.of(C, A, B), lead.round());
        assertEquals(rounds, asked.size(), "the same round");
        assertEquals(all, lead.ahead(all));

        // Somewhere else by then: a new round from there, the old one until it is ready.
        lead.pause(start, all);
        later = List.of(1, 0, 2);
        Vec3 there = new Vec3(40, 70, 0);
        assertEquals(B, step(lead, there, all));
        assertEquals(rounds + 1, asked.size());
        assertEquals(List.of(2, 0, 1), followed);

        // Found during the pause, and nothing else to do.
        lead.pause(there, List.of(A, C));
        assertEquals(A, step(lead, there, List.of(A, C)));
        assertNull(lead.pause(there, List.of()));
        assertNull(step(lead, there, List.of()));
    }

    /** A is behind a wall: the way leads past B, which is behind another wall. */
    @Test
    void aDetourKeepsTheTarget() {
        var lead = lead(false);
        var all = List.of(A, B, C);
        ways.put(A, List.of(new Vec3(0, 70, 0), new Vec3(40, 70, 0), new Vec3(40, 70, 40), new Vec3(0, 70, 40)));
        ways.put(B, List.of(new Vec3(28, 70, 0), new Vec3(28, 70, -60), B));
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all));
        for (int x = 4; x <= 40; x += 4) {
            var here = new Vec3(x, 70, 0);
            ways.put(A, List.of(here, new Vec3(40, 70, 0), new Vec3(40, 70, 40), new Vec3(0, 70, 40)));
            assertEquals(A, step(lead, here, all), "at " + x);
        }
        // A fall: no way for a moment, and B is right there.
        ways.remove(A);
        assertEquals(A, step(lead, new Vec3(40, 70, 0), all));
        assertEquals(A, step(lead, new Vec3(40, 70, 0), all));
        assertEquals(List.of(A, B), lead.marked(List.of(B, A, C), 2));
        // Lost for good.
        for (int i = 0; i < 12; i++) lead.follow(new Vec3(40, 70, 0), true);
        assertEquals(B, step(lead, new Vec3(36, 70, 0), all));
    }

    @Test
    void aMuchShorterWayWinsOnceAndForAll() {
        var lead = lead(false);
        var all = List.of(A, B);
        ways.put(A, List.of(new Vec3(0, 70, 0), new Vec3(100, 70, 0), new Vec3(100, 70, 20)));
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all));
        ways.put(B, List.of(new Vec3(0, 70, 0), B));
        assertEquals(B, step(lead, new Vec3(0, 70, 0), all));
        assertEquals(B, step(lead, new Vec3(0, 70, 0), all), "not back");
        assertEquals(A, step(lead, new Vec3(0, 70, 0), List.of(A)), "found");
    }

    @Test
    void aFarNeighbourCostsNoSearch() {
        var lead = lead(false);
        ways.put(A, List.of(new Vec3(0, 70, 0), A));
        step(lead, new Vec3(0, 70, 0), List.of(A, C));
        searches = 0;
        step(lead, new Vec3(0, 70, 1), List.of(A, C));
        assertEquals(2, searches, "only its own way, asked again");
    }

    @Test
    void anEmptyPlaceIsLeftForLast() {
        var lead = lead(false);
        var all = List.of(A, B);
        ways.put(A, List.of(new Vec3(0, 70, 0), A));
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all));
        ways.remove(A);
        assertEquals(A, step(lead, new Vec3(0, 70, 18), all));
        ways.put(A, List.of(new Vec3(0, 70, 36), A));
        assertEquals(B, step(lead, new Vec3(0, 70, 36), all));
        assertEquals(List.of(B), lead.ahead(all));
        assertEquals(A, step(lead, new Vec3(0, 70, 36), List.of(A)), "the last one again");
    }

    /** The way around the wall begins four blocks from the place. */
    @Test
    void standingBehindTheWallIsNoVisit() {
        for (boolean skips : List.of(false, true)) {
            var lead = lead(skips);
            var all = List.of(A, B);
            var wall = new Vec3(0, 70, 16);
            ways.clear();
            assertEquals(A, step(lead, wall, all), "nothing loaded yet");
            ways.put(A, List.of(wall, new Vec3(0, 70, -20), new Vec3(-60, 70, 20)));
            assertEquals(A, step(lead, wall, all));
            assertEquals(A, step(lead, wall, all));
            for (int z = 12; z >= -20; z -= 4) assertEquals(A, step(lead, new Vec3(0, 70, z), all), skips + " at " + z);
        }
    }

    /** B is nearer, but the round goes to C first. D has no way. */
    @Test
    void theRoundDecidesAndIsFollowed() {
        var lead = lead(false);
        var d = new Vec3(0, 70, -8);
        var all = List.of(d, A, B, C);
        var here = new Vec3(0, 70, 0);
        for (var p : List.of(A, B, C)) ways.put(p, List.of(here, p));
        assertEquals(d, step(lead, here, all), "until it is there: the nearest");
        assertTrue(lead.news(), "wants to be asked");
        assertEquals(d, step(lead, here, all));
        assertFalse(lead.news());
        assertEquals(List.of(all), asked);
        plan = List.of(3, 1, 2);
        lead.follow(here, true);
        assertTrue(lead.news(), "for a player who stands still");
        assertEquals(C, step(lead, here, all));
        assertFalse(lead.news());
        assertEquals(List.of(C, A, B), lead.round());
        assertEquals(List.of(C, d, A), lead.marked(all, 3));
        for (int x = 4; x < 200; x += 4) {
            var at = new Vec3(x, 70, 0);
            ways.put(C, List.of(at, C));
            assertEquals(C, step(lead, at, all), "past B at " + x);
        }
        assertEquals(1, asked.size(), "nothing asked on the way");
        assertEquals(A, step(lead, C, List.of(d, A, B)), "found: the next one");
        assertEquals(1, asked.size(), "in turn: the round goes on");
        plan = null;
        assertEquals(A, step(lead, C, List.of(d, A)), "another was found by chance");
        assertEquals(2, asked.size());
        assertEquals(List.of(1), followed);
        plan = List.of();
        assertEquals(d, step(lead, A, List.of(d)), "the one without a way comes last, but it comes");
    }

    @Test
    void aSkipAStrayAndALossAskAgain() {
        var lead = lead(false);
        var all = List.of(A, B, C);
        var here = new Vec3(0, 70, 0);
        for (var p : all) ways.put(p, List.of(here, p));
        plan = List.of(0, 1, 2);
        step(lead, here, all);
        assertEquals(A, step(lead, here, all));
        // Somewhere else: what is left of the way grows.
        ways.put(A, List.of(new Vec3(-10, 70, 0), here, A));
        step(lead, new Vec3(-10, 70, 0), all);
        assertEquals(1, asked.size());
        ways.put(A, List.of(new Vec3(-20, 70, 0), here, A));
        step(lead, new Vec3(-20, 70, 0), all);
        plan = List.of(2, 0, 1);
        assertEquals(C, step(lead, new Vec3(-20, 70, 0), all));
        assertEquals(2, asked.size());
        assertEquals(List.of(0, 1, 2), followed, "with what was followed");
        // A fall is short, a loss is not.
        ways.remove(C);
        for (int i = 0; i < 4; i++) step(lead, here, all);
        assertEquals(2, asked.size());
        for (int i = 0; i < 20; i++) step(lead, here, all);
        assertEquals(3, asked.size(), "once");
        // Stood at it and left: not on the round any more.
        ways.put(C, List.of(C, C));
        step(lead, C, all);
        plan = List.of(1, 0);
        assertEquals(B, step(lead, new Vec3(180, 70, 0), all));
        assertEquals(List.of(A, B), asked.getLast());
    }

    /** The ways changed, and the new order still goes to a place that was found since it was asked for. */
    @Test
    void anOrderThatCountsAFoundPlaceIsNotFollowed() {
        var lead = lead(false);
        var here = new Vec3(0, 70, 0);
        for (var p : List.of(A, B, C)) ways.put(p, List.of(here, p));
        plan = List.of(0, 1, 2);
        step(lead, here, List.of(A, B, C));
        assertEquals(A, step(lead, here, List.of(A, B, C)));
        assertEquals(B, step(lead, A, List.of(B, C)));
        plan = List.of(2, 0, 1);
        later = List.of(0, 1);
        assertEquals(B, step(lead, A, List.of(B, C)));
        assertEquals(List.of(B, C), asked.getLast(), "asked for what is open");
        assertEquals(List.of(0, 1), followed);
        assertEquals(2, asked.size());
        assertEquals(B, step(lead, A, List.of(B, C)));
        assertEquals(List.of(B, C), lead.round());
        assertEquals(2, asked.size(), "once");
    }

    @Test
    void aPlaceAtHandWithoutAWayIsTakenAlong() {
        var lead = lead(false);
        var d = new Vec3(20, 73, 0);
        var all = List.of(B, C, d);
        var here = new Vec3(0, 70, 0);
        for (var p : List.of(B, C)) ways.put(p, List.of(here, p));
        plan = List.of(0, 1);
        step(lead, here, all);
        assertEquals(B, step(lead, new Vec3(14, 70, 0), all));
        assertEquals(d, step(lead, new Vec3(19, 70, 0), all));
        assertEquals(d, step(lead, new Vec3(25, 70, 0), all));
        assertEquals(B, step(lead, new Vec3(36, 70, 0), all), "nothing there: back to the round");
        assertEquals(B, step(lead, new Vec3(20, 70, 0), all), "and not again");
    }

    @Test
    void offIsOff() {
        var lead = lead(false);
        var all = List.of(A, B);
        ways.put(A, List.of(new Vec3(0, 70, 0), new Vec3(40, 70, 0), A));
        step(lead, new Vec3(0, 70, 0), all);
        assertTrue(lead.held());
        settings.set(Setting.toggle("world.walked_paths.enabled", true), false);
        assertEquals(B, step(lead, new Vec3(25, 70, 0), all));
        assertTrue(lead.way().isEmpty());
        assertFalse(lead.held());
        plan = List.of(1, 0);
        assertEquals(A, step(lead, new Vec3(0, 70, 0), all), "no round either");
        assertEquals(List.of(), lead.round());
        assertFalse(lead.news());
    }
}
