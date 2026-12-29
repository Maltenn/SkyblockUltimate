package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.core.world.Footing.Kind;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WalkedPathBookTest {
    private static final Id OWNER = Id.of("test.paths");
    /** Thin walls: from, to, along x or z. */
    private record Wall(double x1, double z1, double x2, double z2) {}

    @TempDir Path folder;
    private Kernel kernel;
    private WalkedPathBook book;
    private ValuePublisher<String> island, server;
    private Subscription learning;
    private final List<Wall> walls = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();
    private final Footing.Step now = new Footing.Step();
    private double x, y, z;
    private boolean placed;
    private long millis;

    @BeforeEach
    void start() {
        start(Runnable::run);
        warp("hub", "mini1A");
    }

    private void start(Executor io) {
        kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var values = new ValueRegistry(kernel.clientThread());
        island = values.publish(SkyblockValues.ISLAND);
        server = values.publish(SkyblockValues.SERVER);
        book = new WalkedPathBook(kernel.clientThread(), values, kernel.scheduler()::scopedTo,
                () -> Instant.ofEpochMilli(millis), folder, io, problems::add);
        book.setFooting(new Footing() {
            @Override public boolean read(Step into) {
                into.set(now.x, now.y, now.z, now.kind, now.placed, 0.75);
                return true;
            }
            @Override public boolean walkable(double ax, double ay, double az, double bx, double by, double bz) {
                return !blocked(ax, ay, az, bx, by, bz);
            }
            @Override public boolean blocked(double ax, double ay, double az, double bx, double by, double bz) {
                for (int i = 0; i < walls.size(); i++) {
                    if (cross(walls.get(i), ax, az, bx, bz)) return true;
                }
                return false;
            }
        });
        learning = book.learn(OWNER);
    }

    private static boolean cross(Wall w, double ax, double az, double bx, double bz) {
        return side(w.x1, w.z1, w.x2, w.z2, ax, az) != side(w.x1, w.z1, w.x2, w.z2, bx, bz)
                && side(ax, az, bx, bz, w.x1, w.z1) != side(ax, az, bx, bz, w.x2, w.z2);
    }

    private static boolean side(double ax, double az, double bx, double bz, double px, double pz) {
        return (bx - ax) * (pz - az) - (bz - az) * (px - ax) > 0;
    }

    private void warp(String to, String lobby) {
        // As in the game: features stop, the values go, and everything starts again.
        learning.close();
        island.clear();
        server.clear();
        server.set(lobby);
        island.set(to);
        learning = book.learn(OWNER);
        placed = true;
    }

    private void tick(double nx, double ny, double nz, Kind kind) {
        x = nx;
        y = ny;
        z = nz;
        now.set(nx, ny, nz, kind, placed, 0.75);
        placed = false;
        kernel.tick();
    }

    private void teleport(double nx, double ny, double nz) {
        placed = true;
        tick(nx, ny, nz, Kind.GROUND);
    }

    private void walk(double toX, double toZ) { move(toX, y, toZ, Kind.GROUND, 0.28); }

    private void move(double toX, double toY, double toZ, Kind kind, double pace) {
        double fromX = x, fromY = y, fromZ = z;
        int steps = (int) Math.ceil(Math.max(Math.hypot(toX - x, toZ - z), Math.abs(toY - y)) / pace);
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            tick(fromX + (toX - fromX) * t, fromY + (toY - fromY) * t, fromZ + (toZ - fromZ) * t, kind);
        }
    }

    private Vec3 feet() { return new Vec3(x, y, z); }
    private Route route(double tx, double tz) { return book.trail().to(feet(), new Vec3(tx, 70, tz)); }

    /** From here over every point, nothing in between closed by a wall. */
    private double open(Route route) {
        double length = 0;
        Vec3 from = feet();
        for (Vec3 to : route.points()) {
            for (Wall w : walls) assertFalse(cross(w, from.x(), from.z(), to.x(), to.z()), from + " to " + to);
            length += from.distanceTo(to);
            from = to;
        }
        return length;
    }

    @Test
    void aWayAskedForFromElsewhereBeginsThere() {
        teleport(0.5, 70, 0.5);
        walk(60.5, 0.5);
        // The player is nearer to the exit than the place the way is asked from.
        walk(40.5, 0.5);
        Route way = book.trail().to(new Vec3(10.5, 70, 0.5), new Vec3(60.5, 70, 0.5));
        assertFalse(way.isEmpty());
        assertTrue(way.points().getFirst().distanceTo(new Vec3(10.5, 70, 0.5)) <= 3, "begins at " + way.points().getFirst());
        assertTrue(route(60.5, 0.5).points().getFirst().distanceTo(feet()) <= 3);
    }

    /** Round the end of a long wall and back along its other side. */
    private void aroundTheWall() {
        walls.add(new Wall(-100, 0, 30, 0));
        teleport(0, 70, -8);
        walk(0, -0.5);
        walk(30.6, -0.4);
        walk(30.6, 0.4);
        walk(0, 0.4);
    }

    @Test
    void standingOnAPillarBesideTheWayKeepsIt() {
        aroundTheWall();
        walk(0, 14);
        teleport(6, 73, -4);
        for (int i = 0; i < 40; i++) tick(6, 73, -4, Kind.GROUND);
        var route = route(0, 14);
        assertTrue(route.points().size() > 8, "" + route);
        assertFalse(route.joined(), "the stretch to the way is unknown");
    }

    /** Six blocks away behind the wall, or 25 along this side: the way to the first goes past the second. */
    @Test
    void aRoundGoesByTheWayNotByTheStraightLine() {
        aroundTheWall();
        Vec3 behind = new Vec3(0, 70, -6), along = new Vec3(25, 70, 3), unknown = new Vec3(2, 70, 40);
        var round = book.round();
        round.over(List.of(behind, unknown, along), List.of());
        var order = round.from(feet());
        assertEquals(List.of(2, 0), order, "and nobody knows a way to the other one");
        walk(5, 0.4);
        assertSame(order, round.from(feet()), "nothing new on every step");
        round.over(List.of(behind), List.of(0));
        assertEquals(List.of(0), round.from(feet()));
        round.over(List.of(unknown), List.of());
        assertEquals(List.of(), round.from(feet()));
        learning.close();
        round.over(List.of(behind), List.of());
        assertEquals(List.of(), round.from(feet()), "nobody learns, no ways");
        learning = book.learn(OWNER);
        assertEquals(List.of(0), round.from(feet()));
        warp("dynamic", "mini2B");
        assertEquals(List.of(), round.from(feet()), "no ways are kept here");
    }

    @Test
    void leadsAroundAWallNotThroughIt() {
        aroundTheWall();
        Route back = route(0, -8);
        assertTrue(back.joined());
        assertEquals(69, open(back), 3, back.points().toString());
        assertTrue(back.points().getLast().distanceTo(new Vec3(0, 70, -8)) < 1);
        assertTrue(book.known() > 62 && book.known() < 76, "" + book.known());
        // Walking the same ground again learns next to nothing new.
        long before = book.known();
        walk(30.6, 0.5);
        walk(30.6, -0.5);
        walk(0, -0.5);
        assertTrue(book.known() - before < 5, before + " then " + book.known());
    }

    @Test
    void drawsKnownGroundSolidAndTheRestFaint() {
        aroundTheWall();
        Route route = route(0, -8);
        var lines = route.lines(0xff7aa2f7, true);
        assertEquals(route.points().size(), lines.size());
        for (Shape shape : lines.subList(0, lines.size() - 1)) {
            var line = (Shape.Line) shape;
            assertFalse(line.throughWalls());
            assertEquals(0xff7aa2f7, line.argb());
        }
        var rest = (Shape.Line) lines.getLast();
        assertEquals(new Vec3(0, 70, -8), rest.to());
        assertEquals(0x557aa2f7, rest.argb());
        assertTrue(rest.throughWalls());
    }

    private static double nearest(Vec3 from, Vec3 to, Vec3 middle) {
        double least = Double.MAX_VALUE;
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            least = Math.min(least, middle.distanceTo(from.add((to.x() - from.x()) * t, (to.y() - from.y()) * t, (to.z() - from.z()) * t)));
        }
        return least;
    }

    /** From the player over every point to the target, nothing nearer to the middle than this. */
    private void keepsOut(Route route, Vec3 middle, double radius) {
        assertFalse(route.isEmpty());
        Vec3 from = feet();
        for (Vec3 to : route.points()) {
            assertTrue(nearest(from, to, middle) > radius - 0.05, from + " to " + to);
            from = to;
        }
        assertTrue(nearest(from, route.target(), middle) > radius - 0.05, "the last stretch");
    }

    /** A straight stretch of own ground from 0 to 40, and a longer one round it by z = 12. */
    private void twoWays() {
        teleport(0, 70, 0);
        walk(40, 0);
        walk(40, 12);
        walk(0, 12);
        walk(0, 0);
        walk(1, 0);
    }

    @Test
    void oneTrailKeepsOutAndAnotherToTheSameTargetDoesNot() {
        twoWays();
        var target = new Vec3(40, 70, 0);
        // Smaller than one step: both ends of the step lie outside.
        var small = new Avoided(new Vec3(20.4, 70, 0.3), 0.6);
        var round = book.trail();
        var straight = book.trail();
        round.avoid(List.of(small));
        for (int i = 0; i < 3; i++) {
            keepsOut(round.to(feet(), target), small.middle(), small.radius());
            assertTrue(open(round.to(feet(), target)) > 55);
            assertTrue(open(straight.to(feet(), target)) < 45);
        }
        Route same = round.to(feet(), target);
        round.avoid(List.of(new Avoided(new Vec3(20.4, 70, 0.3), 0.6)));
        assertSame(same, round.to(feet(), target), "the same places are no news");
        round.avoid(List.of(new Avoided(new Vec3(20, 70, 12), 3)));
        assertTrue(open(round.to(feet(), target)) < 45, "another place, another way");
        round.avoid(List.of(small, new Avoided(new Vec3(20, 70, 12), 3)));
        assertSame(Route.NONE, round.to(feet(), target), "none around: no way, not one through");
        round.avoid(List.of());
        assertTrue(open(round.to(feet(), target)) < 45);
        assertThrows(IllegalArgumentException.class, () -> new Avoided(target, 0));
    }

    @Test
    void aDangerCountsForEveryTrailBesideItsOwnPlaces() {
        twoWays();
        var target = new Vec3(40, 70, 0);
        var here = new Avoided(new Vec3(20, 70, 0), 3);
        var there = new Avoided(new Vec3(20, 70, 12), 3);
        var first = book.trail();
        var second = book.trail();
        second.avoid(List.of(there));
        assertTrue(open(first.to(feet(), target)) < 45);
        var dangers = book.dangers(Id.of("test.dangers"));
        dangers.set(List.of(here));
        Route round = first.to(feet(), target);
        assertTrue(open(round) > 55, "asked for before the danger, led round it now");
        assertSame(Route.NONE, second.to(feet(), target), "its own place closes the other way");
        dangers.set(List.of(new Avoided(new Vec3(20, 70, 0), 3)));
        assertSame(round, first.to(feet(), target), "the same places are no news");
        second.avoid(List.of());
        assertTrue(open(second.to(feet(), target)) > 55, "dangers stay when a trail drops its own");
        dangers.close();
        assertTrue(open(first.to(feet(), target)) < 45);
        dangers.set(List.of(here));
        assertTrue(open(first.to(feet(), target)) < 45, "closed for good");
    }

    @Test
    void walkedToTheEndItNeverComesBackThroughThePlace() {
        twoWays();
        var target = new Vec3(40, 70, 0);
        var middle = new Vec3(20, 70, 6);
        // Reaches almost to both ways: beside the line, the straight stretch to it could cut through.
        var trail = book.trail();
        trail.avoid(List.of(new Avoided(middle, 5.5), new Avoided(new Vec3(30, 70, 0), 1)));
        int asked = 0;
        for (Route route = trail.to(feet(), target); !route.isEmpty() && asked < 400; route = trail.to(feet(), target), asked++) {
            keepsOut(route, middle, 5.5);
            Vec3 next = route.points().stream().filter(p -> p.distanceTo(feet()) > 0.3).findFirst().orElse(target);
            double away = next.distanceTo(feet());
            walk(x + (next.x() - x) * Math.min(1, 1 / away), z + (next.z() - z) * Math.min(1, 1 / away));
        }
        assertTrue(feet().distanceTo(target) < 4, "ended at " + feet());
        // Off the way on the far side of the place, the line does not point through it.
        teleport(20, 70, 12);
        assertFalse(trail.to(feet(), target).isEmpty());
        for (double off = 11.8; off > 11.5; off -= 0.1) walk(20, off);
        keepsOut(trail.to(feet(), target), middle, 5.5);
        placed = true;
        tick(20, 70, 0.2, Kind.CARRIED);
        for (int i = 0; i < 12; i++) {
            Route route = trail.to(feet(), target);
            if (!route.isEmpty()) keepsOut(route, middle, 5.5);
            tick(20, 70, 0.2, Kind.CARRIED);
        }
        keepsOut(trail.to(feet(), target), middle, 5.5);
    }

    @Test
    void insideAPlaceTheWayLeadsOutAndNotBackIn() {
        twoWays();
        var place = new Avoided(new Vec3(20, 70, 0), 3);
        var trail = book.trail();
        trail.avoid(List.of(place));
        teleport(18.5, 70, 0);
        Route out = trail.to(feet(), new Vec3(40, 70, 0));
        assertFalse(out.isEmpty());
        assertTrue(open(out) > 60, "out the way they came, then round: " + out);
        boolean left = false;
        Vec3 from = feet();
        for (Vec3 to : out.points()) {
            assertTrue(nearest(from, to, place.middle()) > (left ? 2.95 : 0.45));
            left |= to.distanceTo(place.middle()) > 3;
            from = to;
        }
        assertTrue(left);
        // A target inside has no way to it.
        teleport(0, 70, 0);
        assertSame(Route.NONE, trail.to(feet(), new Vec3(19, 70, 0)));
    }

    @Test
    void sameRouteUntilThePlayerMovesOnAndNothingPerTick() {
        aroundTheWall();
        var trail = book.trail();
        var target = new Vec3(0, 70, -8);
        Route first = trail.to(feet(), target);
        assertSame(first, trail.to(feet(), target));
        int left = first.points().size();
        walk(10, 0.4);
        Route later = trail.to(feet(), target);
        assertTrue(later.points().size() < left && !later.isEmpty());
        walk(30.6, 0.4);
        trail.to(feet(), target);
        walk(30.6, -0.4);
        trail.to(feet(), target);
        walk(0, -0.4);
        trail.to(feet(), target);
        walk(0, -7);
        assertTrue(trail.to(feet(), target).isEmpty(), "at the end the way is done");
        assertTrue(book.trail().to(feet(), 0, -8).isEmpty());
    }

    @Test
    void everyKindOfJumpInPlaceLeavesNoStep() {
        List<Runnable> jumps = List.of(
                () -> teleport(60, 70, 0),
                // A warp of two blocks through a wall is still not a step.
                () -> { walls.add(new Wall(1, -9, 1, 9)); teleport(2, 70, 0); walk(60, 0); },
                () -> move(60, 70, 0, Kind.CARRIED, 0.7),
                // A launch pad: high, then down far away.
                () -> { move(10, 78, 0, Kind.AIR, 0.7); move(60, 70, 0, Kind.AIR, 0.7); },
                // Flat, but further than legs jump.
                () -> move(60, 71, 0, Kind.AIR, 0.7),
                // Faster than legs, as with a hook.
                () -> { tick(3, 71, 0, Kind.AIR); tick(6, 71, 0, Kind.AIR); teleport(60, 70, 0); },
                () -> { move(1, 40, 0, Kind.AIR, 0.7); tick(1, 40, 0, Kind.GROUND); move(60, 40, 0, Kind.GROUND, 0.28);
                    teleport(60, 70, 0); },
                () -> move(0.5, 90, 0, Kind.HELD, 0.8));
        for (int i = 0; i < jumps.size(); i++) {
            book.forget();
            teleport(-20, 70, 0);
            walk(0, 0);
            jumps.get(i).run();
            move(x + 20, y, z, Kind.GROUND, 0.28);
            Route back = book.trail().to(feet(), new Vec3(-20, 70, 0));
            assertTrue(back.points().stream().noneMatch(p -> p.x() < 0.4), "case " + i + " " + back);
        }
    }

    @Test
    void aJumpOverAGapIsAStepBothWays() {
        teleport(0, 70, 0);
        walk(10, 0);
        move(12, 71.2, 0, Kind.AIR, 0.35);
        move(14, 70, 0, Kind.AIR, 0.35);
        walk(30, 0);
        assertFalse(route(0, 0).isEmpty());
        teleport(0, 70, 0);
        assertFalse(route(30, 0).isEmpty());
    }

    @Test
    void aLedgeGoesDownOnly() {
        teleport(0, 76, 0);
        walk(20, 0);
        move(21, 70, 0, Kind.AIR, 0.6);
        tick(21, 70, 0, Kind.GROUND);
        walk(40, 0);
        Route up = book.trail().to(feet(), new Vec3(0, 76, 0));
        assertTrue(up.points().stream().allMatch(p -> p.y() < 71), "no way back up " + up);
        teleport(0, 76, 0);
        Route down = route(40, 0);
        assertFalse(down.isEmpty());
        assertTrue(down.points().stream().anyMatch(p -> p.x() > 19 && p.x() < 20.5 && p.y() == 76), "over the edge " + down);
        // The part before the ledge is ordinary ground.
        walk(18, 0);
        assertFalse(book.trail().to(feet(), new Vec3(0, 76, 0)).isEmpty());
    }

    @Test
    void treadingWaterForAnHourKeepsTheWay() {
        teleport(0, 70, 0);
        walk(20, 0);
        for (int i = 0; i < 72_000; i++) tick(20, 70 + Math.sin(i * 0.15) * 0.8, 0, Kind.HELD);
        // Out of the water with a hop, after a wait that filled the memory for one stretch.
        tick(20.3, 70.4, 0, Kind.AIR);
        tick(20.6, 70.2, 0, Kind.AIR);
        tick(20.9, 70, 0, Kind.GROUND);
        y = 70;
        walk(40, 0);
        assertFalse(route(0, 0).isEmpty());
        assertTrue(route(0, 0).points().getLast().x() < 1);
        assertTrue(book.known() < 45, "" + book.known());
    }

    @Test
    void aBoostedJumpGoesUpToTheLedgeNotIntoIt() {
        teleport(0, 70, 0);
        walk(8, 0);
        // Two blocks up onto a ledge that starts at 10.
        for (double[] at : new double[][] {{8.4, 70.6}, {8.8, 71.2}, {9.2, 71.7}, {9.6, 72.1}, {10, 72.3}, {10.4, 72.4},
                {10.8, 72.3}, {11.2, 72.1}}) tick(at[0], at[1], 0, Kind.AIR);
        tick(11.5, 72, 0, Kind.GROUND);
        walk(30, 0);
        teleport(0, 70, 0);
        Route up = book.trail().to(feet(), new Vec3(30, 72, 0));
        assertTrue(up.points().getLast().x() > 29, "" + up);
        assertTrue(up.points().stream().noneMatch(p -> p.x() > 10 && p.y() < 71.9), "inside the ledge " + up);
    }

    @Test
    void loopsTakeTheShorterSide() {
        teleport(0, 70, 0);
        walk(0, 40);
        walk(20, 40);
        walk(20, 0);
        walk(0, 0);
        walk(0, 10);
        assertEquals(22, open(route(20, 0)) - 8, 3);
        walk(0, 34);
        assertEquals(20 + 6 + 10, open(route(20, 30)), 3);
    }

    @Test
    void aCutOffPartIsNeverClaimed() {
        teleport(0, 70, 0);
        walk(30, 0);
        teleport(100, 70, 0);
        walk(140, 0);
        teleport(0, 70, 0);
        assertTrue(route(140, 0).isEmpty(), "saves too little of 140 blocks");
        Route near = route(45, 0);
        assertEquals(30, near.points().getLast().x(), 1, "as far as it is known, then unknown");
        assertEquals(45, near.target().x());
    }

    @Test
    void aWayNearbyIsOfferedFromOutside() {
        teleport(0, 70, 0);
        walk(40, 0);
        placed = true;
        tick(0, 70, 8, Kind.CARRIED);
        Route route = route(40, 0);
        assertFalse(route.joined());
        assertEquals(0, route.points().getFirst().x(), 1);
        placed = true;
        tick(0, 70, 30, Kind.CARRIED);
        assertTrue(route(40, 0).isEmpty());
    }

    @Test
    void aNewWallClosesTheStepBehindIt() {
        teleport(0, 70, 0);
        walk(30, 0);
        teleport(0, 70, 0);
        var trail = book.trail();
        assertFalse(trail.to(feet(), new Vec3(30, 70, 0)).isEmpty());
        walls.add(new Wall(16, -5, 16, 5));
        assertFalse(trail.to(feet(), new Vec3(30, 70, 0)).isEmpty(), "not seen from here");
        for (int i = 1; i <= 14; i++) {
            walk(i, 0);
            trail.to(feet(), new Vec3(30, 70, 0));
        }
        for (int i = 0; i < 12; i++) tick(14, 70, 0, Kind.GROUND);
        assertTrue(trail.to(feet(), new Vec3(30, 70, 0)).isEmpty());
        // Another way round is taken as soon as it is walked.
        walk(14, 6);
        walk(18, 6);
        walk(18, 0);
        teleport(0, 70, 0);
        Route round = book.trail().to(feet(), new Vec3(30, 70, 0));
        assertFalse(round.isEmpty());
        open(round);
    }

    @Test
    void survivesAWarpAndARestart() {
        aroundTheWall();
        warp("combat_1", "mini2B");
        assertTrue(book.here());
        assertEquals(0, book.known());
        warp("hub", "mini9Z");
        teleport(0, 70, 0.4);
        assertFalse(route(0, -8).isEmpty());
        long before = book.known();
        book.flush();
        start(Runnable::run);
        warp("hub", "mini1A");
        assertEquals(before, book.known());
        teleport(0, 70, 0.4);
        assertFalse(route(0, -8).isEmpty());
        assertEquals(List.of(), problems);
    }

    @Test
    void changingPlacesStayPerLobbyAndPrivateOnesOut() throws IOException {
        warp("crystal_hollows", "mini3C");
        teleport(300, 70, 300);
        walk(330, 300);
        warp("crystal_hollows", "mini4D");
        assertEquals(0, book.known());
        warp("crystal_hollows", "mini3C");
        assertTrue(book.known() > 25);
        millis += 521 * 60_000L;
        warp("hub", "mini1A");
        warp("crystal_hollows", "mini3C");
        assertEquals(0, book.known(), "a new lobby under an old name");
        for (String mode : List.of("dynamic", "garden", "dungeon", "kuudra", "something_new")) {
            warp(mode, "mini5E");
            assertFalse(book.here());
            teleport(0, 70, 0);
            walk(20, 0);
            assertEquals(0, book.known());
        }
        book.flush();
        try (var files = Files.list(folder)) {
            assertEquals(List.of(), files.toList());
        }
    }

    @Test
    void aDamagedFileFallsBackThenStartsAgain() throws IOException {
        aroundTheWall();
        book.flush();
        walk(-5, 0.4);
        book.flush();
        Path file = folder.resolve("hub.bin");
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length / 2] ^= 5;
        Files.write(file, bytes);
        start(Runnable::run);
        warp("hub", "mini1A");
        assertTrue(book.known() > 50, "the backup");
        assertEquals(List.of(), problems);
        Files.write(file, new byte[] {1, 2, 3});
        Files.write(AtomicFiles.backupOf(file), bytes);
        start(Runnable::run);
        warp("hub", "mini1A");
        assertEquals(0, book.known());
        assertEquals(1, problems.size());
        teleport(0, 70, 0);
        walk(30, 0);
        assertTrue(book.known() > 25);
    }

    @Test
    void aFileThatCannotBeReadIsNeverReplaced() throws IOException {
        // A folder in its place fails the same way as a file another program holds.
        Path file = folder.resolve("the_end.bin");
        Files.createDirectory(file);
        warp("combat_3", "mini2B");
        assertEquals(1, problems.size());
        teleport(0, 70, 0);
        walk(30, 0);
        assertTrue(book.known() > 25, "still learns for now");
        book.flush();
        assertTrue(Files.isDirectory(file));
        assertEquals(1, problems.size(), "" + problems);
        assertTrue(book.forget(), "the player may still throw it away");
    }

    @Test
    void readsAndWritesOnTheWorker() {
        aroundTheWall();
        book.flush();
        var worker = new ArrayDeque<Runnable>();
        start(worker::add);
        warp("hub", "mini1A");
        teleport(0, 70, 0.4);
        assertEquals(0, book.known(), "still loading");
        assertTrue(route(0, -8).isEmpty());
        while (!worker.isEmpty()) worker.poll().run();
        teleport(0, 70, 0.4);
        teleport(0, 70, 0.4);
        assertFalse(route(0, -8).isEmpty());
        walk(0, 20);
        int before = worker.size();
        for (int i = 0; i < 1300; i++) tick(x, y, z, Kind.GROUND);
        assertEquals(before + 1, worker.size(), "one save a minute");
        for (int i = 0; i < 1300; i++) tick(x, y, z, Kind.GROUND);
        assertEquals(before + 1, worker.size(), "and none without news");
    }

    @Test
    void forgetsTheIslandOnDiskToo() throws IOException {
        aroundTheWall();
        book.flush();
        walk(0, 10);
        book.flush();
        var trail = book.trail();
        assertFalse(trail.to(feet(), new Vec3(0, 70, -8)).isEmpty());
        Files.writeString(folder.resolve("hub.bin.broken"), "kept aside earlier");
        assertTrue(book.forget());
        assertTrue(trail.to(feet(), new Vec3(0, 70, -8)).isEmpty());
        assertEquals(0, book.known());
        assertFalse(Files.exists(AtomicFiles.backupOf(folder.resolve("hub.bin"))));
        assertFalse(Files.exists(AtomicFiles.brokenOf(folder.resolve("hub.bin"))));
        assertEquals(0, WalkGraph.decode(Files.readAllBytes(folder.resolve("hub.bin"))).size());
        assertFalse(book.forget());
    }

    @Test
    void withoutALearnerThereIsOnlyTheStraightLine() {
        aroundTheWall();
        learning.close();
        assertSame(WalkedPaths.Route.NONE, route(0, -8));
        learning = book.learn(OWNER);
        teleport(0, 70, 0.4);
        assertFalse(route(0, -8).isEmpty());
    }

    @Test
    void aStepCostsNoMemory() {
        aroundTheWall();
        var trail = book.trail();
        var target = new Vec3(0, 70, -8);
        for (int round = 0; round < 3; round++) {
            walk(29, 0.4);
            walk(0, 0.4);
        }
        Vec3 here = feet();
        trail.to(here, target);
        // What the compiler leaves behind while warming up is not ours either.
        for (int i = 0; i < 30; i++) bytes(() -> kernel.scheduler().tick());
        long known = book.known();
        long idle = bytes(() -> kernel.scheduler().tick());
        assertEquals(known, book.known(), "nothing new on the same ground");
        learning.close();
        kernel.scheduler().scopedTo(OWNER).every(1, () -> {});
        kernel.scheduler().tick();
        long without = bytes(() -> kernel.scheduler().tick());
        // The scheduler's own cost is not ours.
        assertTrue(idle - without < 2_000, idle + " bytes in 1000 ticks, " + without + " without paths");
        learning = book.learn(OWNER);
        teleport(0, 70, 0.4);
        trail.to(here, target);
        long asked = bytes(() -> trail.to(here, target));
        assertTrue(asked < 2_000, asked + " bytes for 1000 questions");
    }

    private long bytes(Runnable each) {
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 1000; i++) {
            double at = i % 200 < 100 ? i % 100 * 0.25 : 25 - i % 100 * 0.25;
            now.set(at, 70, 0.4, Kind.GROUND, false, 0.75);
            each.run();
        }
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    // The ground itself, read from loaded chunks.

    private TerrainSearchTest.Blocks blocks = TerrainSearchTest.FLAT;
    private int loaded = 6;

    private void survey() {
        book.setTerrain(new TerrainSource() {
            @Override public boolean available() { return true; }
            @Override public int chunkX() { return (int) Math.floor(x) >> 4; }
            @Override public int chunkZ() { return (int) Math.floor(z) >> 4; }
            @Override public int radius() { return loaded; }
            // Its ground is at height 70, as everywhere in this test.
            @Override public int lowest() { return 0; }
            @Override public java.util.function.Supplier<byte[][]> copy(int cx, int cz) {
                return () -> {
                    byte[][] sections = new byte[8][4096];
                    for (int s = 0; s < 8; s++) for (int i = 0; i < 4096; i++) {
                        int by = s * 16 + (i >> 8) - 60;
                        sections[s][i] = by < 0 || by > 63 ? 0 : (byte) blocks.at(cx * 16 + (i & 15), by, cz * 16 + (i >> 4 & 15));
                    }
                    return sections;
                };
            }
        });
        surveying = book.surveyed(OWNER);
    }

    private Subscription surveying;

    private Route asked(WalkedPaths.Trail trail, double tx, double tz) {
        Route route = Route.NONE;
        for (int i = 0; i < 30; i++) {
            tick(x, y, z, Kind.GROUND);
            route = trail.to(feet(), new Vec3(tx, 70, tz));
        }
        return route;
    }

    private double along(Route route) {
        return route.isEmpty() ? 0 : feet().distanceTo(route.points().getFirst()) + TerrainSearch.length(route.points(), route.ground());
    }

    @Test
    void theBestWayReplacesALongerWalkedOneAndStays() {
        survey();
        teleport(.5, 70, .5);
        walk(.5, 40.5);
        walk(60.5, 40.5);
        walk(60.5, .5);
        teleport(.5, 70, .5);
        var trail = book.trail();
        var known = trail.to(feet(), new Vec3(60.5, 70, .5));
        assertEquals(140, along(known), 5, "at once the way that is known");
        var best = asked(trail, 60.5, .5);
        assertEquals(60, along(best), 1);
        assertSame(best, asked(trail, 60.5, .5), "nothing new, nothing drawn again");
        for (double at = 1; at < 57; at += .28) {
            tick(at, 70, .5 + Math.sin(at), Kind.GROUND);
            best = trail.to(feet(), new Vec3(60.5, 70, .5));
            assertTrue(along(best) <= 62 - at + 4, at + ": " + along(best));
        }
        assertTrue(book.survey().ways() >= 1 && book.survey().known() - book.survey().best() > 70, "" + book.survey());
    }

    @Test
    void aNewWallIsFoundAndPassed() {
        survey();
        teleport(.5, 70, .5);
        var trail = book.trail();
        assertEquals(40, along(asked(trail, 40.5, .5)), 1);
        blocks = TerrainSearchTest.with((bx, by, bz) -> bx == 20 && Math.abs(bz) < 12 && by > 9 && by < 14 ? TerrainCodes.SOLID : 0);
        for (int cz = -2; cz < 2; cz++) book.changed(1, cz);
        for (int i = 0; i < 100; i++) asked(trail, 40.5, .5);
        var around = asked(trail, 40.5, .5);
        assertEquals(2 * Math.hypot(20, 12), along(around), 3);
    }

    @Test
    void theGroundIsKeptPerIslandAndForgotten() {
        survey();
        teleport(.5, 70, .5);
        for (int i = 0; i < 200; i++) tick(x, y, z, Kind.GROUND);
        int chunks = book.survey().chunks();
        assertEquals(13 * 13, chunks);
        warp("the_park", "mini2B");
        loaded = 0;
        assertTrue(Files.exists(folder.resolve("hub.ground")));
        warp("hub", "mini3C");
        teleport(.5, 70, .5);
        assertEquals(chunks, book.survey().chunks());
        assertEquals(70, along(asked(book.trail(), 70.5, .5)), 1, "over ground seen on the last visit");
        surveying.close();
        assertEquals(0, book.survey().chunks());
        surveying = book.surveyed(OWNER);
        assertTrue(book.forget());
        assertFalse(Files.exists(folder.resolve("hub.ground")));
        assertEquals(List.of(), problems);
        warp("garden", "mini4D");
        tick(x, y, z, Kind.GROUND);
        assertEquals(0, book.survey().chunks(), "no private island");
    }

    @Test
    void theBestWayKeepsOutOfPlacesToo() {
        survey();
        teleport(.5, 70, .5);
        var trail = book.trail();
        trail.avoid(List.of(new Avoided(new Vec3(20.5, 70, .5), 6)));
        var route = asked(trail, 40.5, .5);
        assertFalse(route.isEmpty());
        assertTrue(route.points().stream().allMatch(p -> p.distanceTo(new Vec3(20.5, 70, .5)) >= 5.9), route.points().toString());
    }

    @Test
    void aTargetNobodyCanReachKeepsTheKnownAnswer() {
        survey();
        blocks = TerrainSearchTest.with((bx, by, bz) -> bx == 20 && by > 9 ? TerrainCodes.SOLID : 0);
        teleport(.5, 70, .5);
        assertTrue(asked(book.trail(), 40.5, .5).isEmpty());
    }

    /** A wall beside the player: the place behind it is near in a straight line and far on foot. */
    private void wallBeside() {
        blocks = TerrainSearchTest.with((bx, by, bz) -> bx == 6 && Math.abs(bz) < 60 && by > 9 && by < 14 ? TerrainCodes.SOLID : 0);
        survey();
        teleport(.5, 70, .5);
    }

    private static final Vec3 BEHIND = new Vec3(12.5, 70, .5), OPEN = new Vec3(-30.5, 70, .5), OFF = new Vec3(-60.5, 70, 10.5);

    @Test
    void placesAreComparedOverTheGround() {
        wallBeside();
        var walks = book.walks();
        var places = List.of(BEHIND, OPEN, new Vec3(900, 70, 0));
        // All that is known is the place the player stands on, and that is beside the first one, wall or not.
        assertEquals(List.of(12.0, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY), walks.from(feet(), places));
        for (int i = 0; i < 80; i++) {
            tick(x, y, z, Kind.GROUND);
            walks.from(feet(), places);
        }
        var found = walks.from(feet(), places);
        assertEquals(120, found.get(0), 10);
        assertEquals(31, found.get(1), 2);
        assertEquals(Double.POSITIVE_INFINITY, found.get(2));
        assertSame(found, walks.from(feet(), places), "nothing new");
        // Other places: what is known of the old ones stays until the new answer is there.
        var fewer = walks.from(feet(), List.of(OPEN, OFF));
        assertEquals(found.get(1), fewer.get(0));
        tick(x, y, z, Kind.GROUND);
        assertEquals(61, walks.from(feet(), List.of(OPEN, OFF)).get(1), 4);
        surveying.close();
        assertEquals(Double.POSITIVE_INFINITY, walks.from(feet(), places).get(1), "the known ways alone again");
        warp("garden", "mini4D");
        assertEquals(3, walks.from(feet(), places).size());
    }

    @Test
    void aRoundBeginsWithTheShortestWalk() {
        wallBeside();
        for (int i = 0; i < 100; i++) tick(x, y, z, Kind.GROUND);
        var round = book.round();
        round.over(List.of(BEHIND, OFF, OPEN), List.of());
        List<Integer> order = null;
        for (int i = 0; i < 20 && order == null; i++) {
            tick(x, y, z, Kind.GROUND);
            order = round.from(feet());
        }
        assertEquals(List.of(2, 1, 0), order);
        surveying.close();
        round.over(List.of(BEHIND, OFF, OPEN), List.of());
        assertEquals(List.of(), round.from(feet()) == null ? round.from(feet()) : List.of(), "no known way");
    }
}
