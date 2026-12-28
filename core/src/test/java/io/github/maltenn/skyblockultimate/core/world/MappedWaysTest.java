package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Trail;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.core.data.WayFix;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.core.world.Footing.Kind;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The ways that come with the mod, on the real files. */
class MappedWaysTest {
    private static final Id OWNER = Id.of("test.paths");
    private static final Vec3 HUB = new Vec3(0.5, 77, -1.5), FARMING_PAD = new Vec3(85.5, 72, -151.5);

    /** From a warp to somewhere far on the same island, at foot height. */
    private record Trip(String mode, String island, Vec3 from, Vec3 to) {}

    private static final List<Trip> TRIPS = List.of(
            new Trip("hub", "hub", HUB, FARMING_PAD),
            new Trip("mining_3", "dwarven_mines", new Vec3(-48.5, 200, -121.5), new Vec3(136.5, 127, 78.5)),
            new Trip("mining_3", "dwarven_mines", new Vec3(0.5, 128, 200.5), new Vec3(91.5, 152, 384.5)),
            new Trip("crimson_isle", "crimson_isle", new Vec3(-360.5, 80, -430.5), new Vec3(-372.5, 117, -988.5)),
            new Trip("rift", "the_rift", new Vec3(-44.5, 122, 69.5), new Vec3(-28.5, 71, 314.5)),
            new Trip("safari", "safari", new Vec3(-49.5, 68, 22.5), new Vec3(19.5, 68, -23.5)),
            new Trip("lotus_atoll", "lotus_atoll", new Vec3(-13.5, 71, -0.5), new Vec3(99.5, 68, -6.5)),
            new Trip("crystal_hollows", "crystal_hollows", new Vec3(514.5, 106, 551.5), new Vec3(358.5, 167, 535.5)),
            new Trip("combat_1", "spiders_den", new Vec3(-202.5, 83, -232.5), new Vec3(-383.5, 119, -261.5)));

    @TempDir Path folder;
    private Kernel kernel;
    private WalkedPathBook book;
    private ValuePublisher<String> island, server;
    private ValuePublisher<Boolean> alpha;
    private Subscription mapped;
    private final List<String> problems = new ArrayList<>();
    private Vec3 feet = HUB;
    private Kind kind = Kind.GROUND;
    private boolean placed;
    /** Closed between these x while crossing this z, at any height. */
    private Double wallZ;
    private double wallFrom = -1e9, wallTo = 1e9, wallTop = 1e9;

    @BeforeEach
    void start() {
        start(Runnable::run);
    }

    private void start(Executor io) {
        kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
        var values = new ValueRegistry(kernel.clientThread());
        island = values.publish(SkyblockValues.ISLAND);
        server = values.publish(SkyblockValues.SERVER);
        alpha = values.publish(SkyblockValues.ALPHA);
        book = new WalkedPathBook(kernel.clientThread(), values, kernel.scheduler()::scopedTo, () -> Instant.EPOCH, folder, io, problems::add);
        book.setFooting(new Footing() {
            @Override public boolean read(Step into) {
                into.set(feet.x(), feet.y(), feet.z(), kind, placed, 0.75);
                placed = false;
                return true;
            }
            @Override public boolean walkable(double ax, double ay, double az, double bx, double by, double bz) { return false; }
            @Override public boolean blocked(double ax, double ay, double az, double bx, double by, double bz) {
                if (wallZ == null || (az < wallZ) == (bz < wallZ)) return false;
                double t = (wallZ - az) / (bz - az), x = ax + (bx - ax) * t;
                return x > wallFrom && x < wallTo && ay + (by - ay) * t < wallTop;
            }
        });
        book.learn(OWNER);
        mapped = book.mapped(OWNER);
        server.set("mini1A");
        island.set("hub");
    }

    @Test
    void theGroundForAMapIsThereWhileMappedIsOn() {
        var hub = book.mappedGround();
        assertTrue(hub.size() > 500, "stretches: " + hub.size());
        assertSame(hub, book.mappedGround());
        for (var s : hub) assertTrue(Math.abs(s.to().y() - s.from().y()) <= 1.2 * s.from().distanceTo(s.to()) + 1);
        server.set("mini2B");
        assertSame(hub, book.mappedGround(), "the same map on another server");
        island.set("dwarven_mines");
        kernel.tick();
        assertTrue(book.mappedGround().stream().anyMatch(s -> s.from().distanceTo(new Vec3(5.5, 128, 308.5)) < 4));
        mapped.close();
        assertEquals(List.of(), book.mappedGround());
        mapped = book.mapped(OWNER);
        island.set("crystal_hollows");
        kernel.tick();
        assertTrue(book.mappedGround().size() > 500);
        island.set("mineshaft");
        assertEquals(List.of(), book.mappedGround());
    }

    private void teleport(Vec3 to) {
        placed = true;
        feet = to;
        kernel.tick();
    }

    private void walk(Vec3 to) {
        Vec3 from = feet;
        int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.28));
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            feet = from.add((to.x() - from.x()) * t, (to.y() - from.y()) * t, (to.z() - from.z()) * t);
            kernel.tick();
        }
    }

    private static double length(Route route) {
        double sum = 0;
        for (int i = 1; i < route.points().size(); i++) sum += route.points().get(i - 1).distanceTo(route.points().get(i));
        return sum;
    }

    /** The point to walk to: the first one, or the one after it when standing there. */
    private int ahead(Route route) {
        return route.points().size() > 1 && route.points().getFirst().distanceTo(feet) < 0.1 ? 1 : 0;
    }

    private static boolean all(Route route, Ground ground) {
        return !route.isEmpty() && route.ground().stream().allMatch(g -> g == ground);
    }

    /** Whether one step of the file leads from a to b, in that direction. */
    private static boolean onAStep(MappedWays ways, Vec3 a, Vec3 b) {
        for (int step = 0; step < ways.steps(); step++) {
            double from = along(ways, step, a), to = along(ways, step, b);
            if (from >= 0 && to >= 0 && to > from) return true;
        }
        return false;
    }

    private static double along(MappedWays ways, int step, Vec3 p) {
        double ax = ways.x(step, 0), ay = ways.y(step, 0), az = ways.z(step, 0);
        double dx = ways.x(step, 1) - ax, dy = ways.y(step, 1) - ay, dz = ways.z(step, 1) - az;
        double t = ((p.x() - ax) * dx + (p.y() - ay) * dy + (p.z() - az) * dz) / (dx * dx + dy * dy + dz * dz);
        if (t < -1e-9 || t > 1 + 1e-9) return -1;
        return p.distanceTo(new Vec3(ax + dx * t, ay + dy * t, az + dz * t)) < 1e-6 ? Math.max(0, t) : -1;
    }

    @Test
    void everyIslandHoldsWhatTheScriptCounted() throws IOException {
        List<String> table;
        try (var in = MappedWays.class.getResourceAsStream("/skyblockultimate/ways/ways.csv")) {
            table = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("#")).toList();
        }
        assertEquals(19, table.size(), "a header and eighteen islands");
        for (String line : table.subList(1, table.size())) {
            String[] row = line.split(",");
            var ways = MappedWays.load(row[0]);
            assertEquals(Integer.parseInt(row[1]), ways.size(), line);
            assertEquals(Integer.parseInt(row[3]), ways.steps(), line);
            int oneWay = 0, leaps = 0, left = 0, seen = 0;
            for (int step = 0; step < ways.steps(); step++) {
                int twin = ways.twin(step);
                if (twin < 0) oneWay++;
                else assertTrue(ways.twin(twin) == step && ways.from(twin) == ways.to(step) && ways.to(twin) == ways.from(step));
                if (ways.leap(step)) leaps++;
                assertTrue(ways.leap(step) || ways.length(step) < 100 && ways.cost(step) > ways.length(step) - 0.01, line);
            }
            for (int n = 0; n < ways.size(); n++) {
                for (int step = ways.first(n); step < ways.first(n + 1); step++, seen++) assertEquals(n, ways.from(step));
            }
            assertEquals(ways.steps(), seen);
            for (int i = 6; i < row.length; i++) left += Integer.parseInt(row[i]);
            assertEquals(Integer.parseInt(row[4]), oneWay, line);
            assertEquals(Integer.parseInt(row[5]), leaps, line);
            assertEquals(Integer.parseInt(row[2]), ways.steps() + left, "every step is kept or left out by a rule: " + line);
        }
        assertNull(MappedWays.load("glacite_mineshafts"));
    }

    /** Fairy Souls from another source (NotEnoughUpdates-REPO, MIT): both know the same two maps. */
    @Test
    void theSoulsOfTheSafariAndTheAtollLieAtKnownGround() throws IOException {
        var souls = java.util.Map.of(
                "safari", List.of(new Vec3(-76, 40, -32), new Vec3(40, 63, -14), new Vec3(-162, 60, 63), new Vec3(5, 106, 18)),
                "lotus_atoll", List.of(new Vec3(1, 70, -15), new Vec3(12, 66, 28), new Vec3(24, 142, -68), new Vec3(70, 118, 8),
                        new Vec3(86, 65, -12), new Vec3(89, 78, 27)));
        for (var island : souls.entrySet()) {
            var ways = MappedWays.load(island.getKey());
            for (Vec3 soul : island.getValue()) {
                double nearest = Double.POSITIVE_INFINITY;
                for (int n = 0; n < ways.size(); n++) nearest = Math.min(nearest, ways.distance(n, soul.x() + 0.5, soul.y(), soul.z() + 0.5));
                assertTrue(nearest < 3, island.getKey() + " " + soul + ": " + nearest);
            }
        }
    }

    @Test
    void leadsOnTheFirstVisit() throws IOException {
        for (Trip trip : TRIPS) {
            island.set(trip.mode);
            var ways = MappedWays.load(trip.island);
            teleport(trip.from);
            Trail trail = book.trail();
            Route route = trail.to(feet, trip.to);
            assertTrue(route.joined(), trip + " " + route);
            assertTrue(route.points().getLast().distanceTo(trip.to) < 1.5, trip + " ends at " + route.points().getLast());
            assertTrue(length(route) < 4 * trip.from.distanceTo(trip.to), trip + " " + length(route));
            for (int i = 1; i < route.points().size(); i++) {
                Vec3 a = route.points().get(i - 1), b = route.points().get(i);
                assertTrue(route.ground().get(i) != Ground.WALKED && onAStep(ways, a, b), trip + ": " + a + " to " + b);
            }
            // Walked to the end, the way only gets shorter, and it is done there.
            double left = length(route);
            for (int i = 1; i < 2000 && !route.isEmpty(); i++) {
                int on = ahead(route);
                Vec3 next = route.points().get(on);
                if (route.ground().get(on) == Ground.LEAP) teleport(next);
                else walk(next);
                route = trail.to(feet, trip.to);
                assertTrue(length(route) <= left + 0.01, trip + " got longer at " + feet);
                left = length(route);
            }
            assertTrue(route.isEmpty() && feet.distanceTo(trip.to) < 4, trip + " stopped at " + feet);
            assertEquals(List.of(), problems);
        }
    }

    @Test
    void everyStepSaysWhatItIsMadeOf() {
        teleport(HUB);
        Route route = book.trail().to(feet, FARMING_PAD);
        assertTrue(route.firm() && all(route, Ground.MAPPED));
        var lines = route.lines(0xff7aa2f7, true);
        for (int i = 0; i < lines.size() - 1; i++) {
            var line = (Shape.Line) lines.get(i);
            assertEquals(0xff7aa2f7, line.argb());
            assertFalse(line.throughWalls());
            assertEquals(Ground.MAPPED, line.ground());
            assertEquals(route.points().get(i + 1).add(0, Route.LIFT, 0), line.to());
        }
        island.set("foraging_1");
        // Birch Park's pad: on it, the way goes on where it puts the player.
        teleport(new Vec3(-313.5, 81, -9.5));
        var trail = book.trail();
        var jungle = new Vec3(-343.5, 90, -4.5);
        route = trail.to(feet, jungle);
        assertTrue(route.ground().contains(Ground.LEAP), "" + route);
        int leap = route.ground().indexOf(Ground.LEAP);
        var over = (Shape.Line) route.lines(0xff7aa2f7, true).get(leap - 1);
        assertEquals(0x557aa2f7, over.argb());
        assertEquals(Ground.LEAP, over.ground());
    }

    @Test
    void ownGroundWinsWhereBothLeadThere() {
        teleport(HUB);
        Route way = book.trail().to(feet, FARMING_PAD);
        var points = new ArrayList<>(way.points());
        for (Vec3 p : points) walk(p);
        teleport(HUB);
        Route own = book.trail().to(feet, FARMING_PAD);
        assertTrue(all(own, Ground.WALKED), "" + own.ground());
        // Known half of the way: own ground first, then the map; and from the other end the other way round.
        assertTrue(book.forget());
        teleport(HUB);
        for (Vec3 p : points.subList(0, points.size() / 2)) walk(p);
        teleport(HUB);
        assertMixed(book.trail().to(feet, FARMING_PAD), Ground.WALKED, Ground.MAPPED);
        teleport(FARMING_PAD);
        assertMixed(book.trail().to(feet, HUB), Ground.MAPPED, Ground.WALKED);
    }

    private static void assertMixed(Route route, Ground first, Ground then) {
        int changes = 0;
        for (int i = 2; i < route.ground().size(); i++) if (route.ground().get(i) != route.ground().get(i - 1)) changes++;
        assertEquals(1, changes, "" + route.ground());
        assertTrue(route.ground().get(1) == first && route.ground().getLast() == then, "" + route.ground());
    }

    /** From the player to the target, against a place to avoid. */
    private void keepsOut(Route route, Avoided place) {
        assertFalse(route.isEmpty(), "no way around " + place);
        var line = new ArrayList<>(route.points());
        line.addFirst(feet);
        line.add(route.target());
        for (int i = 1; i < line.size(); i++) {
            Vec3 a = line.get(i - 1), b = line.get(i);
            for (int s = 0; s <= 100; s++) {
                Vec3 p = a.add((b.x() - a.x()) * s / 100, (b.y() - a.y()) * s / 100, (b.z() - a.z()) * s / 100);
                assertTrue(p.distanceTo(place.middle()) > place.radius() - 0.05, a + " to " + b);
            }
        }
    }

    @Test
    void mappedGroundLeadsAroundAPlaceOnOwnGround() {
        teleport(HUB);
        Route before = book.trail().to(feet, FARMING_PAD);
        for (Vec3 p : before.points()) walk(p);
        teleport(HUB);
        var trail = book.trail();
        assertTrue(all(trail.to(feet, FARMING_PAD), Ground.WALKED));
        Vec3 on = before.points().get(before.points().size() / 2);
        var place = new Avoided(on.add(0.4, 0, 0.4), 3);
        trail.avoid(List.of(place));
        Route around = trail.to(feet, FARMING_PAD);
        keepsOut(around, place);
        assertTrue(around.ground().contains(Ground.WALKED) && around.ground().contains(Ground.MAPPED), "" + around.ground());
        assertTrue(length(around) > length(before));
        assertSame(around, trail.to(feet, FARMING_PAD));
        assertTrue(all(book.trail().to(feet, FARMING_PAD), Ground.WALKED), "every other trail goes on as before");
        for (int i = 0; i < 2000 && !around.isEmpty(); i++) {
            keepsOut(around, place);
            walk(around.points().get(ahead(around)));
            around = trail.to(feet, FARMING_PAD);
        }
        assertTrue(feet.distanceTo(FARMING_PAD) < 4, "stopped at " + feet);
        // All round the target: no way.
        teleport(HUB);
        trail.avoid(List.of(new Avoided(FARMING_PAD, 6)));
        assertSame(Route.NONE, trail.to(feet, FARMING_PAD));
    }

    @Test
    void aWallClosesAMappedStepUntilTheGameEnds() {
        teleport(HUB);
        var trail = book.trail();
        Route before = trail.to(feet, FARMING_PAD);
        // Across the way about 60 blocks in, and 12 to each side.
        int at = 1;
        while (before.points().get(at).distanceTo(HUB) < 60) at++;
        Vec3 a = before.points().get(at);
        wallZ = a.z() - 1;
        wallFrom = a.x() - 12;
        wallTo = a.x() + 12;
        assertSame(before, trail.to(feet, FARMING_PAD), "not seen from here");
        Route route = before;
        for (int i = 0; i < 2000 && !route.isEmpty(); i++) {
            Vec3 from = feet, next = route.points().get(ahead(route));
            assertFalse((from.z() < wallZ) != (next.z() < wallZ) && from.x() > wallFrom && from.x() < wallTo, "through the wall");
            walk(next);
            route = trail.to(feet, FARMING_PAD);
        }
        assertTrue(feet.distanceTo(FARMING_PAD) < 4, "round the wall to the end, not " + feet);
        // Back on the island later the step is still closed, seen or not.
        wallZ = null;
        book.forget();
        island.set("garden");
        island.set("hub");
        teleport(HUB);
        assertNotEquals(before.points(), book.trail().to(feet, FARMING_PAD).points());
    }

    /** Structures stand elsewhere in the next lobby, so what one closed there may be open here. */
    @Test
    void aWallOfTheHollowsClosesAStepOnlyInItsLobby() {
        Vec3 from = new Vec3(514.5, 106, 551.5), to = new Vec3(358.5, 167, 535.5);
        island.set("crystal_hollows");
        teleport(from);
        Route before = book.trail().to(feet, to);
        assertTrue(before.joined());
        wallZ = 540.0;
        wallFrom = 509.0;
        wallTo = 518.0;
        teleport(new Vec3(513.5, 106, 544.5));
        var trail = book.trail();
        for (int i = 0; i < 40; i++) {
            trail.to(feet, to);
            kernel.tick();
        }
        wallZ = null;
        teleport(from);
        assertNotEquals(before.points(), book.trail().to(feet, to).points());
        server.set("mini2B");
        teleport(from);
        assertEquals(before.points(), book.trail().to(feet, to).points());
    }

    @Test
    void aRiseBetweenTwoMappedPlacesIsNoWall() {
        teleport(HUB);
        Route before = book.trail().to(feet, FARMING_PAD);
        Vec3 a = before.points().get(2);
        wallZ = a.z() - 1;
        wallTop = a.y() + 0.9;
        assertEquals(before, book.trail().to(feet, FARMING_PAD));
    }

    @Test
    void offMeansWalkedGroundOnly() {
        teleport(HUB);
        var trail = book.trail();
        assertFalse(trail.to(feet, FARMING_PAD).isEmpty());
        mapped.close();
        mapped.close();
        assertSame(Route.NONE, trail.to(feet, FARMING_PAD));
        book.mapped(OWNER);
        assertFalse(trail.to(feet, FARMING_PAD).isEmpty());
    }

    @Test
    void onlyOnPublicIslandsOfTheLiveNetwork() {
        for (String mode : List.of("mineshaft", "dynamic", "garden", "dungeon", "kuudra", "dark_auction",
                "something_new")) {
            island.set(mode);
            teleport(HUB);
            assertSame(Route.NONE, book.trail().to(feet, FARMING_PAD), mode);
        }
        alpha.set(true);
        island.set("hub");
        teleport(HUB);
        assertTrue(book.here());
        assertSame(Route.NONE, book.trail().to(feet, FARMING_PAD));
        alpha.set(false);
        teleport(HUB);
        assertFalse(book.trail().to(feet, FARMING_PAD).isEmpty());
        assertEquals(List.of(), problems);
    }

    /** The Base Camp lies in the same world as the Mines, but nobody walks there: no way is better than one to a wall. */
    @Test
    void noWayToGroundThatDoesNotHangTogether() {
        island.set("mining_3");
        teleport(new Vec3(-48.5, 200, -121.5));
        assertTrue(book.trail().to(feet, new Vec3(0.5, 128, 200.5)).isEmpty());
    }

    @Test
    void aDamagedFileIsAnError() throws IOException {
        byte[] bytes;
        try (var in = MappedWays.class.getResourceAsStream("/skyblockultimate/ways/the_park.bin")) {
            bytes = in.readAllBytes();
        }
        assertEquals(372, MappedWays.decode(bytes).size());
        for (int at : new int[] {0, 300, bytes.length - 1}) {
            byte[] broken = bytes.clone();
            broken[at] ^= 9;
            assertThrows(IOException.class, () -> MappedWays.decode(broken));
        }
        assertThrows(IOException.class, () -> MappedWays.decode(new byte[0]));
    }

    @Test
    void aFileThatDoesNotLoadIsToldOnceAndOwnGroundStillWorks() {
        book.setMaps((name, fixes) -> { throw new IOException("damaged"); });
        for (int i = 0; i < 3; i++) {
            island.set("garden");
            island.set("hub");
        }
        assertEquals(1, problems.size(), "" + problems);
        teleport(HUB);
        assertSame(Route.NONE, book.trail().to(feet, FARMING_PAD));
        walk(HUB.add(30, 0, 0));
        assertTrue(all(book.trail().to(feet, HUB), Ground.WALKED));
    }

    @Test
    void nothingMappedIsCountedSavedOrForgotten() throws IOException {
        teleport(HUB);
        var trail = book.trail();
        assertFalse(trail.to(feet, FARMING_PAD).isEmpty());
        assertEquals(0, book.known());
        walk(HUB.add(6, 0, 0));
        trail.to(feet, FARMING_PAD);
        assertTrue(book.known() <= 7, "" + book.known());
        book.flush();
        var saved = WalkGraph.decode(Files.readAllBytes(folder.resolve("hub.bin")));
        assertTrue(saved.size() < 6, "" + saved.size());
        for (int n = 0; n < saved.size(); n++) assertEquals(HUB.z(), saved.z(n), 0.2);
        assertTrue(book.forget());
        assertEquals(0, book.known());
        assertFalse(trail.to(feet, FARMING_PAD).isEmpty(), "the map stays");
        assertFalse(book.forget());
    }

    @Test
    void doesNotFlickerBesideTheWay() {
        for (double aside : new double[] {0, 2, 4}) {
            book.forget();
            teleport(HUB.add(aside, 0, 0));
            var trail = book.trail();
            Route last = trail.to(feet, FARMING_PAD);
            Vec3 end = last.points().getLast();
            for (Vec3 p : last.points()) {
                Vec3 to = p.add(aside, 0, 0), from = feet;
                int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.28));
                for (int i = 1; i <= steps; i++) {
                    double t = i / (double) steps;
                    feet = from.add((to.x() - from.x()) * t, (to.y() - from.y()) * t, (to.z() - from.z()) * t);
                    kernel.tick();
                    Route now = trail.to(feet, FARMING_PAD);
                    if (now.isEmpty()) {
                        assertTrue(feet.distanceTo(FARMING_PAD) < 9, aside + " beside: lost at " + feet);
                        continue;
                    }
                    assertEquals(end, now.points().getLast());
                    // Never another way: what is left of the same one.
                    if (last != now && !last.isEmpty()) assertEquals(last.points().subList(last.points().size() - now.points().size(),
                            last.points().size()), now.points(), aside + " beside, at " + feet);
                    last = now;
                }
            }
        }
    }

    @Test
    void loadsOnTheWorkerAndLateFilesOfAnotherIslandAreDropped() {
        var worker = new ArrayDeque<Runnable>();
        start(worker::add);
        teleport(HUB);
        assertSame(Route.NONE, book.trail().to(feet, FARMING_PAD));
        worker.poll().run();
        teleport(HUB);
        assertEquals(1, worker.size(), "own ground first, then the map");
        island.set("mining_3");
        while (!worker.isEmpty()) worker.poll().run();
        teleport(HUB);
        while (!worker.isEmpty()) worker.poll().run();
        teleport(new Vec3(-48.5, 200, -121.5));
        assertFalse(book.trail().to(feet, new Vec3(136.5, 127, 78.5)).isEmpty());
        assertTrue(worker.isEmpty());
    }

    @Test
    void aRoundIsWorkedOutOnTheWorker() {
        var worker = new ArrayDeque<Runnable>();
        start(worker::add);
        var round = book.round();
        var places = List.of(FARMING_PAD, new Vec3(38.5, 67, -35.5), new Vec3(-38.5, 56.5, -10.5));
        round.over(places, List.of());
        assertNull(round.from(feet), "own ground is not read yet");
        worker.poll().run();
        teleport(HUB);
        assertNull(round.from(feet), "nor the map");
        worker.poll().run();
        teleport(HUB);
        assertNull(round.from(feet));
        assertNull(round.from(feet));
        assertEquals(1, worker.size(), "the distances, once");
        worker.poll().run();
        assertNull(round.from(feet));
        assertEquals(1, worker.size(), "then the order");
        worker.poll().run();
        var order = round.from(feet);
        assertEquals(3, order.size());
        assertEquals(0, order.getLast(), "the far one");

        // One was found: the distances are known, only the order is new.
        round.over(places.subList(0, 2), List.of(1, 0));
        assertNull(round.from(feet));
        assertEquals(1, worker.size());
        // Asked again before it was ready: the late answer is dropped.
        round.over(places.subList(1, 3), List.of());
        assertNull(round.from(feet));
        worker.poll().run();
        assertNull(round.from(feet));
        worker.poll().run();
        assertEquals(List.of(0, 1), round.from(feet).stream().sorted().toList());

        // Another island: nothing of the old map is left.
        round.over(places, List.of());
        assertNull(round.from(feet));
        island.set("mining_3");
        while (!worker.isEmpty()) worker.poll().run();
        teleport(new Vec3(-48.5, 200, -121.5));
        while (!worker.isEmpty()) worker.poll().run();
        teleport(feet);
        for (int i = 0; i < 3; i++) {
            round.from(feet);
            while (!worker.isEmpty()) worker.poll().run();
        }
        assertEquals(List.of(), round.from(feet));
        assertEquals(List.of(), problems);
    }

    @Test
    void aRoundIsAskedAgainWhenTheWaysChange() {
        teleport(HUB);
        var round = book.round();
        round.over(List.of(FARMING_PAD, new Vec3(38.5, 67, -35.5)), List.of());
        var order = round.from(feet);
        assertEquals(List.of(1, 0), order);
        assertSame(order, round.from(feet));
        mapped.close();
        assertEquals(List.of(), round.from(feet));
        mapped = book.mapped(OWNER);
        assertEquals(order, round.from(feet));
    }

    @Test
    void followingCostsNoMemory() {
        teleport(HUB);
        var trail = book.trail();
        trail.to(feet, FARMING_PAD);
        Vec3 here = feet;
        for (int i = 0; i < 20_000; i++) trail.to(here, FARMING_PAD);
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 1000; i++) trail.to(here, FARMING_PAD);
        assertTrue(bean.getCurrentThreadAllocatedBytes() - before < 2_000);
    }

    /** Places dropped from full walked ground: the joins to the map move along. */
    @Test
    void joinsSurviveATrim() throws IOException {
        var ways = MappedWays.load("hub");
        var graph = new WalkGraph(60);
        var ground = new MappedGround(ways, new BitSet());
        for (int i = 0; i < 40; i++) graph.add(ways.x(i), ways.y(i), ways.z(i));
        ground.join(graph);
        for (int i = 40; i < 60; i++) graph.add(ways.x(i), ways.y(i), ways.z(i));
        graph.trim(-1);
        for (int i = 60; i < 63; i++) graph.add(ways.x(i), ways.y(i), ways.z(i));
        ground.join(graph);
        var fresh = new MappedGround(ways, new BitSet());
        fresh.join(graph.places(), graph.trims());
        for (int n = 0; n < graph.size(); n++) assertEquals(joins(fresh, n), joins(ground, n));
    }

    private static List<String> joins(MappedGround ground, int own) {
        var found = new ArrayList<String>();
        for (int j = ground.firstOfOwn(own); j >= 0; j = ground.nextOfOwn(j)) {
            assertEquals(own, ground.own(j));
            found.add(ground.far(j) + " " + ground.cost(j));
        }
        return found.stream().sorted().toList();
    }

    @Test
    void searchingTheLargestIslandIsQuick() throws IOException {
        var ways = MappedWays.load("crimson_isle");
        var graph = new WalkGraph();
        // 6,000 walked places along mapped steps, joined in rows.
        for (int step = 0; graph.size() < WalkGraph.LIMIT; step = (step + 7) % ways.steps()) {
            int row = Math.min(8, WalkGraph.LIMIT - graph.size());
            for (int i = 0; i < row; i++) {
                int n = graph.add(ways.x(step, i / 8.0), ways.y(step, i / 8.0), ways.z(step, i / 8.0));
                if (i > 0) {
                    graph.connect(n, n - 1);
                    graph.connect(n - 1, n);
                }
            }
        }
        var ground = new MappedGround(ways, new BitSet());
        ground.join(graph.places(), graph.trims());
        var search = new WalkSearch();
        var open = new Footing() {
            @Override public boolean read(Step into) { return false; }
            @Override public boolean walkable(double a, double b, double c, double d, double e, double f) { return false; }
            @Override public boolean blocked(double a, double b, double c, double d, double e, double f) { return false; }
        };
        var from = new Vec3(-360.5, 80, -430.5);
        for (int i = 0; i < 300; i++) assertNotNull(search.find(graph, -1, false, ground, open, from, -372.5, 117, -988.5));
        long start = System.nanoTime();
        for (int i = 0; i < 100; i++) search.find(graph, -1, false, ground, open, from, -372.5, 117, -988.5);
        double each = (System.nanoTime() - start) / 100 / 1e6;
        System.out.println("way over the Crimson Isle and 6000 walked places: " + each + " ms");
        assertTrue(each < 25, each + " ms");
    }

    /** Nothing in the way: a search that tries every step ends as the ordinary one. Something in the way: never through it. */
    @Test
    void avoidingFindsTheSameWayOrOneAround() throws IOException {
        var open = new Footing() {
            @Override public boolean read(Step into) { return false; }
            @Override public boolean walkable(double ax, double ay, double az, double bx, double by, double bz) { return false; }
            @Override public boolean blocked(double ax, double ay, double az, double bx, double by, double bz) { return false; }
        };
        var random = new java.util.Random(1312);
        var ways = MappedWays.load("crimson_isle");
        var graph = new WalkGraph();
        var ground = new MappedGround(ways, new BitSet());
        var search = new WalkSearch();
        var far = new WalkAvoid(List.of(new Avoided(new Vec3(5000, 0, 5000), 3)));
        int around = 0, none = 0;
        for (int i = 0; i < 300; i++) {
            Vec3 from = beside(ways, random), to = beside(ways, random);
            WalkWay plain = search.find(graph, -1, false, ground, open, from, to.x(), to.y(), to.z());
            WalkWay same = search.find(graph, -1, false, ground, open, from, to.x(), to.y(), to.z(), far);
            assertEquals(plain == null ? null : plain.points.getLast(), same == null ? null : same.points.getLast());
            if (plain == null || plain.size() < 5) continue;
            Vec3 on = plain.points.get(plain.size() / 2);
            var place = new Avoided(on, 3);
            if (from.distanceTo(on) < 3) continue;
            feet = from;
            WalkWay other = search.find(graph, -1, false, ground, open, from, to.x(), to.y(), to.z(), new WalkAvoid(List.of(place)));
            if (other == null) none++;
            else {
                around++;
                keepsOut(new Route(other.points, true, to, other.ground), place);
            }
        }
        assertTrue(around > 100 && none > 0, around + " around, " + none + " without");
    }

    /** A search ends early once its answer is settled: always the way that a search of the whole island finds. */
    @Test
    void endsEarlyWithTheSameWay() throws IOException {
        var open = new Footing() {
            @Override public boolean read(Step into) { return false; }
            @Override public boolean walkable(double ax, double ay, double az, double bx, double by, double bz) { return false; }
            @Override public boolean blocked(double ax, double ay, double az, double bx, double by, double bz) { return false; }
        };
        var random = new java.util.Random(1304);
        int found = 0, none = 0;
        for (String map : List.of("hub", "the_rift", "spiders_den", "crimson_isle")) {
            var ways = MappedWays.load(map);
            var closed = new BitSet();
            for (int i = 0; i < 60; i++) closed.set(random.nextInt(ways.steps()));
            var graph = new WalkGraph(8000);
            var ground = new MappedGround(ways, closed);
            var early = new WalkSearch();
            var whole = new WalkSearch();
            whole.whole = true;
            for (int i = 0; i < 500; i++) {
                Vec3 from = beside(ways, random), to = beside(ways, random);
                double y = i % 5 == 0 ? Double.NaN : to.y();
                WalkWay a = early.find(graph, -1, false, ground, open, from, to.x(), y, to.z());
                WalkWay b = whole.find(graph, -1, false, ground, open, from, to.x(), y, to.z());
                if (b == null) none++;
                else found++;
                assertEquals(b == null ? null : b.points, a == null ? null : a.points, map + " " + from + " to " + to);
            }
        }
        assertTrue(found > 1000 && none > 20, found + " ways, " + none + " without");
    }

    private static Vec3 beside(MappedWays ways, java.util.Random random) {
        int place = random.nextInt(ways.size());
        return new Vec3(ways.x(place) + random.nextDouble(-5, 5), ways.y(place) + random.nextInt(-3, 4), ways.z(place) + random.nextDouble(-5, 5));
    }

    private static WayFix fix(List<WayFix.Box> closed, WayFix.Line... added) {
        return new WayFix(Id.of("hub.bridge"), "hub", VersionRange.ALL, closed, List.of(added));
    }

    @Test
    void aBoxTakesExactlyTheStepsThroughIt() throws IOException {
        var before = MappedWays.load("hub");
        int gone = before.steps() / 2;
        while (!before.level(gone)) gone++;
        int x = (int) Math.floor(before.x(gone, 0.5)), y = (int) Math.floor(before.y(gone, 0.5)), z = (int) Math.floor(before.z(gone, 0.5));
        var box = new WayFix.Box(x, y, z, x, y, z);
        var after = MappedWays.load("hub", List.of(fix(List.of(box))));
        int cut = 0;
        for (int step = 0; step < before.steps(); step++) {
            if (box.cuts(before.x(step, 0), before.y(step, 0), before.z(step, 0), before.x(step, 1), before.y(step, 1), before.z(step, 1))) cut++;
        }
        assertTrue(cut > 0);
        assertEquals(before.steps() - cut, after.steps());
        for (int step = 0; step < after.steps(); step++) {
            assertFalse(box.cuts(after.x(step, 0), after.y(step, 0), after.z(step, 0), after.x(step, 1), after.y(step, 1), after.z(step, 1)));
        }
    }

    @Test
    void aNewWayHangsOnToTheOldOnes() throws IOException {
        var before = MappedWays.load("hub");
        int x = (int) Math.floor(before.x(0)), y = (int) before.y(0), z = (int) Math.floor(before.z(0));
        var walk = new WayFix.Line(WayFix.Kind.WALK, List.of(List.of(x + 1, y, z), List.of(x + 1, y + 90, z), List.of(x + 9, y + 90, z)));
        var drop = new WayFix.Line(WayFix.Kind.ONE_WAY, List.of(List.of(x + 9, y + 90, z), List.of(x + 9, y + 70, z)));
        var pad = new WayFix.Line(WayFix.Kind.LEAP, List.of(List.of(x + 9, y + 70, z), List.of(x + 400, y + 70, z)));
        var after = MappedWays.load("hub", List.of(fix(List.of(), walk, drop, pad)));
        assertEquals(before.size() + 4, after.size(), "the first point is the place that is there");
        assertEquals(before.steps() + 4 + 1 + 1, after.steps());
        for (int n = before.size(); n < after.size(); n++) assertEquals(after.part(0), after.part(n));
        int leaps = 0;
        for (int step = 0; step < after.steps(); step++) if (after.leap(step) && after.y(after.from(step)) == y + 70 && after.twin(step) < 0) leaps++;
        assertEquals(1, leaps);
    }

    @Test
    void aCorrectionCountsAtOnceAndGoesAgain() {
        teleport(HUB);
        kernel.tick();
        var trail = book.trail();
        var usual = trail.to(feet, FARMING_PAD);
        assertTrue(all(usual, Ground.MAPPED));
        // A slab across the way that is used, somewhere in its middle.
        Vec3 there = usual.points().get(usual.points().size() / 2);
        int x = (int) Math.floor(there.x()), y = (int) Math.floor(there.y()), z = (int) Math.floor(there.z());
        var box = new WayFix.Box(x - 2, y - 2, z - 2, x + 2, y + 2, z + 2);
        book.setWayFixes(List.of(fix(List.of(box))));
        kernel.tick();
        var around = trail.to(feet, FARMING_PAD);
        for (int i = 1; i < around.points().size(); i++) {
            Vec3 a = around.points().get(i - 1), b = around.points().get(i);
            assertFalse(box.cuts(a.x(), a.y(), a.z(), b.x(), b.y(), b.z()));
        }
        assertNotEquals(usual.points(), around.points());
        book.setWayFixes(List.of());
        kernel.tick();
        assertEquals(usual.points(), trail.to(feet, FARMING_PAD).points());
        book.setWayFixes(List.of(new WayFix(Id.of("other"), "the_park", VersionRange.ALL, List.of(box), List.of())));
        kernel.tick();
        assertEquals(usual.points(), trail.to(feet, FARMING_PAD).points(), "another island's");
    }
}
