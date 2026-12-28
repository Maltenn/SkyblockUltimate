package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomRouteTest {
    private static final RoomFrame FRAME = new RoomFrame(-200, 90, -200, 0);
    private final RouteRecorder recorder = new RouteRecorder();
    private long now;

    private static Vec3 at(double x, double y, double z) { return new Vec3(-200 + x, y, -200 + z); }

    private void walk(double x1, double z1, double x2, double z2) { run(x1, z1, x2, z2, .5); }

    /** @param stride blocks between two readings: 2.8 at 500 speed */
    private void run(double x1, double z1, double x2, double z2, double stride) {
        double length = Math.hypot(x2 - x1, z2 - z1);
        for (double d = 0; d < length + stride; d += stride) {
            double t = Math.min(1, d / length);
            step(x1 + (x2 - x1) * t, z1 + (z2 - z1) * t);
        }
    }

    private void step(double x, double z) { step(x, 70, z); }
    private void step(double x, double y, double z) { recorder.feet(at(x + .5, y, z + .5), now += 100); }
    private void warp(boolean sneaking) { recorder.used("ASPECT_OF_THE_VOID", sneaking, now); }

    private RouteRecorder.Leg leg(String kind, double x, double y, double z) {
        recorder.reach(kind, at(x, y, z), now);
        return recorder.take("Andesite", FRAME, kind, at(x, y, z));
    }

    private RoomRoute secret(String kind, double x, double y, double z) {
        var leg = leg(kind, x, y, z);
        return leg == null ? null : leg.route();
    }

    private static List<String> kinds(RoomRoute route) { return route.steps().stream().map(RoomRoute.Step::kind).toList(); }

    @Test void aSecretEndsOneWayAndBeginsTheNext() {
        walk(1, 1, 20, 1);
        var route = secret("chest", 20, 70, 3);
        assertEquals(List.of("walk", "walk", "chest"), kinds(route));
        assertEquals(19, route.cost(), 1.1);
        assertNull(route.from());
        walk(20, 1, 20, 12);
        walk(20, 12, 5, 12);
        route = secret("lever", 4, 71, 12);
        assertEquals("chest", route.from().kind());
        assertEquals(new Vec3(4, -19, 12), route.to().position());
        assertEquals(26, route.cost(), 1.5);
        assertTrue(route.steps().size() <= 6, route.toString());
        assertEquals(route, RoomRoute.read(route.write()));
    }

    @Test void detoursAndFightsDropOutAtAnySpeed() {
        for (double stride : new double[] {.5, 1.4, 2.8, 3.6}) {
            recorder.reset();
            run(1, 1, 10, 1, stride);
            run(10, 1, 10, 20, stride);
            run(11, 20, 11, 1, stride);
            run(11, 1, 24, 1, stride);
            var route = secret("chest", 25, 70, 1);
            assertEquals(23, route.cost(), 4, stride + " " + route);
            assertTrue(route.steps().stream().allMatch(s -> s.z() < 5), stride + " " + route);
        }
    }

    @Test void jumpsAreDrawnOnTheGroundAndFallsWhereTheyHappen() {
        double[] arc = {0, 1.001, 1.249, .754, 0};
        for (int i = 0; i < 24; i++) step(1 + i, 70 + arc[i % 4], 1);
        var route = secret("chest", 25, 70, 1);
        assertTrue(route.between().stream().allMatch(s -> s.y() == -20), route.toString());
        // Off a ledge, twenty blocks down, then on.
        step(24, 70, 4);
        for (double y = 69.4, v = .8; y > 50; y -= v, v += .3) step(25, y, 4.5);
        step(25, 50, 5);
        step(25, 50, 9);
        route = secret("chest", 25, 50, 10);
        assertTrue(route.between().size() >= 3, route.toString());
        assertFalse(kinds(route).contains("warp"));
    }

    @Test void onlyTheirOwnWarpsJoinTwoPlaces() {
        walk(1, 1, 5, 1);
        warp(true);
        step(25, 1);
        assertEquals(List.of("walk", "walk", "warp", "chest"), kinds(secret("chest", 26, 70, 1)));
        recorder.used("ENDER_PEARL", false, now);
        now += 2000;
        step(25, 20);
        assertTrue(kinds(secret("item", 26, 70, 20)).contains("pearl"));
        // A leap to a teammate starts over, in the middle of the room.
        step(3, 3);
        walk(3, 3, 6, 3);
        var leaped = leg("bat", 7, 72, 3);
        assertFalse(leaped.whole());
        assertNull(leaped.route().from());
        warp(true);
        now += 5000;
        step(25, 20);
        walk(25, 20, 28, 20);
        assertNull(secret("chest", 29, 70, 20).from(), "an old click is no warp");
    }

    @Test void aChainOfWarpsWithPingBetween() {
        walk(1, 1, 3, 1);
        // Three clicks before the first answer.
        warp(false);
        now += 50;
        warp(false);
        now += 50;
        warp(false);
        step(14, 74, 1);
        step(25, 78, 1);
        step(25, 78, 12);
        var route = secret("chest", 26, 78, 13);
        assertEquals(List.of("walk", "walk", "warp", "warp", "warp", "chest"), kinds(route));
        assertEquals(12, route.steps().get(2).distance(route.steps().get(1)), 1.5);
        // Two hops within one reading are two hops.
        warp(false);
        warp(false);
        step(1, 78, 12);
        route = secret("chest", 1, 78, 13);
        assertEquals(2, kinds(route).stream().filter("warp"::equals).count(), route.toString());
        recorder.used("HYPERION", false, now);
        step(11, 78, 12);
        assertTrue(kinds(secret("chest", 12, 78, 12)).contains("warp"));
    }

    @Test void aWarpDownThroughTheFloorIsNoFall() {
        walk(1, 1, 5, 1);
        warp(true);
        step(6, 55, 2);
        assertEquals(List.of("walk", "walk", "warp", "chest"), kinds(secret("chest", 7, 55, 2)));
    }

    @Test void aPearlLeavesFromWhereItWasThrown() {
        walk(1, 1, 8, 1);
        recorder.used("ENDER_PEARL", false, now);
        walk(9, 1, 9, 9);
        step(28, 75, 1);
        var route = secret("chest", 29, 75, 1);
        assertEquals(List.of("walk", "walk", "pearl", "chest"), kinds(route));
        assertTrue(route.steps().stream().allMatch(s -> s.z() < 3), route.toString());
        // Straight up, too short to tell from the distance alone.
        recorder.used("ENDER_PEARL", false, now);
        now += 700;
        step(28, 80, 1);
        assertTrue(kinds(secret("item", 28, 80, 1)).contains("pearl"));
    }

    @Test void aGhostLeavesNoWay() {
        walk(1, 1, 10, 1);
        recorder.died();
        for (int i = 0; i < 10; i++) step(10 + i, 70 + i * 2, 1);
        assertNull(secret("chest", 20, 70, 1), "walked there as a ghost");
        walk(20, 2, 20, 10);
        assertEquals(new Vec3(20, -20, 1), secret("chest", 20, 70, 11).from().position());
    }

    @Test void lootAndLateRotationKeepTheWay() {
        walk(1, 1, 10, 1);
        recorder.reach("item", at(10, 70, 1), now);
        walk(10, 1, 20, 1);
        recorder.reach("chest", at(21, 70, 1), now);
        walk(20, 1, 20, 9);
        recorder.reach("chest", at(20, 70, 10), now);
        // Only now the room's rotation is known, and the item was loot.
        recorder.drop("item", at(10, 70, 1));
        var one = recorder.take("Andesite", FRAME, "chest", at(21, 70, 1));
        var two = recorder.take("Andesite", FRAME, "chest", at(20, 70, 10));
        assertEquals(19, one.route().cost(), 1.5);
        assertTrue(one.whole());
        assertEquals(one.route().to(), two.route().from());
        assertEquals(8, two.route().cost(), 1.5);
    }

    @Test void aWarpRightAfterTheClickLeadsToTheNextSecret() {
        walk(1, 1, 5, 1);
        recorder.used("ASPECT_OF_THE_VOID", true, now);
        step(25, 1);
        // The game confirms the chest at 6, 1 only now.
        assertEquals(List.of("walk", "walk", "chest"), kinds(secret("chest", 6, 70, 1)));
        walk(25, 1, 25, 10);
        assertEquals(List.of("chest", "warp", "walk", "chest"), kinds(secret("chest", 25, 70, 11)));
    }

    @Test void quickWarpsAndWitherBladesAreTheirOwn() {
        walk(1, 1, 3, 1);
        recorder.used("ASPECT_OF_THE_VOID", false, now);
        recorder.used("ASPECT_OF_THE_VOID", false, now + 150);
        now += 100;
        step(14, 1);
        step(25, 1);
        assertEquals(List.of("walk", "walk", "warp", "warp", "chest"), kinds(secret("chest", 26, 70, 1)));
        now += 1000;
        recorder.used("NECRON_BLADE", false, now);
        step(15, 1);
        assertEquals(List.of("chest", "warp", "chest"), kinds(secret("chest", 14, 70, 1)));
    }

    @Test void nothingWithoutAWayAndLongVisitsStillFit() {
        assertNull(secret("chest", 1, 70, 1));
        for (int i = 0; i < 14; i++) {
            walk(1, 1 + 2 * i, 29, 1 + 2 * i);
            walk(29, 2 + 2 * i, 1, 2 + 2 * i);
            var route = secret("chest", 0, 70, 1 + 2 * i);
            assertTrue(route == null || route.steps().size() <= RoomRoute.STEPS);
        }
    }

    /**
     * A thousand visits in which everything happens in any order: running in loops, warps and pearls, lag, death, loot, a
     * rotation that comes late. Every way kept was walked: none leads over a place the player was thrown across by the server.
     */
    @Test void randomVisitsLeaveOnlyWaysThatWereWalked() {
        int kept = 0, warps = 0;
        for (int seed = 0; seed < 1000; seed++) {
            var r = new java.util.Random(seed);
            var recorder = new RouteRecorder();
            // Where the player has been since nothing broke the way last.
            var trail = new ArrayList<Vec3>();
            var pending = new ArrayList<Vec3>();
            Vec3 feet = at(2 + r.nextInt(26), 70, 2 + r.nextInt(26));
            long now = 0, thrownAt = -10_000;
            double walked = 0;
            boolean ghost = false;
            for (int step = 0; step < 150; step++) {
                int what = r.nextInt(40);
                Vec3 before = feet;
                if (what == 0 && now - thrownAt > RouteRecorder.PEARL_MS) {
                    // Lag or a leap to a teammate. Right after a throw nobody could tell it from the landing.
                    feet = at(2 + r.nextInt(26), 70, 2 + r.nextInt(26));
                    if (feet.distanceTo(before) > 6) {
                        trail.clear();
                        walked = 0;
                    }
                } else if (what == 1) {
                    recorder.died();
                    ghost = true;
                    trail.clear();
                } else if (what == 2 || what == 3) {
                    boolean pearl = r.nextBoolean(), sneaking = r.nextBoolean();
                    recorder.used(pearl ? "ENDER_PEARL" : "ASPECT_OF_THE_VOID", sneaking, now);
                    thrownAt = now;
                    if (r.nextInt(4) > 0) {
                        // It lands, at once or while the player walks on.
                        for (int wait = r.nextInt(3); wait > 0 && !pearl; wait--) recorder.feet(feet = feet.add(.4, 0, 0), now += 100);
                        Vec3 to = at(2 + r.nextInt(26), 70, 2 + r.nextInt(26));
                        if (to.distanceTo(feet) > 7 && to.distanceTo(feet) < 40) feet = to;
                    }
                } else if (what < 8) {
                    String kind = List.of("chest", "item", "bat", "lever", "essence").get(r.nextInt(5));
                    Vec3 block = RoomMark.block(feet.add(1, 0, 0));
                    recorder.reach(kind, block, now);
                    ghost = false;
                    if (r.nextInt(5) == 0) pending.add(block);
                    else if (r.nextInt(6) == 0) recorder.drop(kind, block);
                    else {
                        var leg = recorder.take("Andesite", FRAME, kind, block);
                        if (leg != null) {
                            kept++;
                            var steps = leg.route().steps();
                            assertTrue(steps.size() <= RoomRoute.STEPS);
                            assertEquals(kind, leg.route().to().kind());
                            assertTrue(leg.route().cost() <= walked + 12, "seed " + seed + ": " + leg.route().cost() + " for " + walked);
                            for (int i = 1; i < steps.size() - 1; i++) {
                                var a = steps.get(i - 1);
                                var b = steps.get(i);
                                if (!b.kind().equals(RoomRoute.WALK)) warps++;
                                if (a.secret() || !b.kind().equals(RoomRoute.WALK)) continue;
                                for (double t = 0; t <= 1; t += .1) {
                                    Vec3 p = FRAME.toWorld(new Vec3(a.x() + (b.x() - a.x()) * t, a.y(), a.z() + (b.z() - a.z()) * t));
                                    assertTrue(trail.stream().anyMatch(q -> q.distanceTo(p) < 5.5), "seed " + seed + ": never walked " + p + " of " + steps);
                                }
                            }
                        }
                        walked = 0;
                        if (trail.isEmpty()) trail.add(feet);
                    }
                    for (var block2 : pending) if (r.nextBoolean()) recorder.drop(kind, block2);
                    pending.clear();
                } else {
                    double turn = r.nextDouble() * 6.3, far = r.nextDouble() * 2.8;
                    feet = new Vec3(Math.clamp(feet.x() + Math.cos(turn) * far, -199, -171), 70 + (r.nextInt(6) == 0 ? .42 : 0),
                            Math.clamp(feet.z() + Math.sin(turn) * far, -199, -171));
                }
                walked += feet.distanceTo(before);
                if (!ghost) trail.add(feet);
                recorder.feet(feet, now += 100);
            }
        }
        assertTrue(kept > 1000 && warps > 100, kept + " ways with " + warps + " warps");
    }

    /** From (x, 1) along x to a chest behind the end. */
    private static RoomRoute way(int x, int length, int z) {
        return new RoomRoute("Andesite", false, List.of(new RoomRoute.Step("walk", x, -20, 1), new RoomRoute.Step("walk", x, -20, 1 + length),
                new RoomRoute.Step("chest", 40, -20, z)));
    }

    private RoomRoutes routes() {
        return new RoomRoutes(new ClipboardText() {
            @Override public Optional<String> read() { return Optional.empty(); }
            @Override public boolean write(String text) { return true; }
        }, () -> Instant.ofEpochMilli(now), () -> null, () -> {});
    }

    @Test void aRoomSlowlyGetsACompleteWay() {
        var routes = routes();
        assertTrue(routes.offer(way(1, 20, 1), true));
        assertFalse(routes.offer(way(2, 18, 1), true), "hardly shorter");
        assertTrue(routes.offer(way(2, 10, 1), true), "clearly shorter from the same door");
        assertEquals(1, routes.in("Andesite").size());
        assertTrue(routes.offer(way(30, 25, 1), true), "another door has its own way");
        assertFalse(routes.offer(way(15, 1, 1), false), "after a leap: only where nothing is known");
        assertTrue(routes.offer(way(15, 1, 9), false));
        assertEquals(2, routes.secrets("Andesite"));
        // Never more than a few per secret, and the longest goes.
        for (int x = 40; x < 100; x += 8) routes.offer(way(x, 30 - x / 8, 1), true);
        assertEquals(4, routes.in("Andesite").stream().filter(r -> r.to().z() == 1).count());
        assertEquals(2, routes.secrets("Andesite"));
        var again = routes();
        again.load(routes.save() + ";Andesite|own|zz");
        assertEquals(routes.in("Andesite"), again.in("Andesite"));
        for (String bad : List.of("", "Andesite|own|", "Nowhere" + way(1, 9, 1).write().substring(8), "Andesite|own|x000000",
                "Andesite|own|.zzzzzz", "Andesite|own|.404040")) {
            assertThrows(IllegalArgumentException.class, () -> RoomRoute.read(bad), bad);
        }
    }

    @Test void aChainFromAnOlderVersionBecomesItsLegs() {
        var steps = new ArrayList<>(way(1, 9, 1).steps());
        steps.add(new RoomRoute.Step("walk", 39, -20, 5));
        steps.add(new RoomRoute.Step("lever", 40, -20, 9));
        steps.add(new RoomRoute.Step("bat", 40, -20, 12));
        var legs = RoomRoute.read(new RoomRoute("Andesite", false, steps).write()).split();
        assertEquals(List.of("chest", "lever", "bat"), legs.stream().map(l -> l.to().kind()).toList());
        assertNull(legs.getFirst().from());
        assertEquals("lever", legs.getLast().from().kind());
        assertTrue(legs.getLast().between().isEmpty());
    }

    private static List<Shape.Line> lines(List<Shape> shapes) {
        return shapes.stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
    }

    private static RoomWay shown(RoomRoute route) {
        var goal = new RoomGoal(route.to(), FRAME.toWorld(route.to().position()));
        return new RoomWay(goal, route.between().stream().map(s -> FRAME.toWorld(s.position()).add(.5, 0, .5)).toList(),
                route.between().stream().map(RoomRoute.Step::kind).toList(), true, true);
    }

    @Test void theLineBeginsWhereThePlayerIs() {
        walk(1, 1, 20, 1);
        walk(20, 1, 20, 20);
        var way = shown(secret("chest", 22, 70, 20));
        var guide = new RouteGuide();
        var lines = lines(guide.draw(way, "1/2", at(10.5, 70, 1.5)));
        assertTrue(lines.size() == 3 || lines.size() == 4, lines.toString());
        assertEquals(at(10.5, 70.6, 1.5), lines.getFirst().from());
        assertEquals(at(22.5, 70.5, 20.5), lines.getLast().to());
        assertTrue(lines.stream().noneMatch(Shape.Line::throughWalls));
        lines = lines(guide.draw(way, "1/2", at(20.5, 70, 10.5)));
        assertEquals(2, lines.size());
        // Off the way: a faint line leads back to it.
        assertEquals(at(12, 70.6, 10), lines(guide.draw(way, "1/2", at(12, 70, 10))).getFirst().from());
        // Worked out, not walked: it looks different, and the unknown rest shows its direction only.
        var guess = new RoomWay(way.goal(), List.of(at(1.5, 70, 1.5), at(11.5, 70, 1.5)), List.of("walk", "walk"), false, false);
        lines = lines(guide.draw(guess, "1/2", at(1.5, 70, 1.5)));
        assertEquals(6, lines.size());
        assertTrue((lines.getLast().argb() >>> 24) < 128);
        assertTrue(lines.subList(0, 5).stream().allMatch(l -> l.ground() == WalkedPaths.Ground.MAPPED));
        assertTrue(lines.stream().noneMatch(Shape.Line::throughWalls));
        // No way known at all: walls hide the direction and the name too.
        var direction = guide.draw(new RoomWay(way.goal(), List.of(), List.of(), false, false), "1/2", at(1.5, 70, 1.5));
        assertEquals(1, lines(direction).size());
        assertTrue(direction.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()
                || s instanceof Shape.Label b && b.throughWalls() || s instanceof Shape.Outline o && o.throughWalls()));
        // Along a worked out way only the stretch under the feet is made anew with every step.
        var far = new RoomWay(way.goal(), List.of(at(1.5, 70, 1.5), at(11.5, 70, 1.5), at(11.5, 70, 21.5)), List.of("walk", "walk", "walk"), false, true);
        var first = lines(guide.draw(far, "1/2", at(1.5, 70, 1.5)));
        var then = lines(guide.draw(far, "1/2", at(3.5, 70, 1.5)));
        assertEquals(16, first.size());
        assertEquals(15, then.size());
        for (int i = 2; i <= 11; i++) assertSame(first.get(first.size() - i), then.get(then.size() - i));
        assertNotEquals(first.getFirst(), then.getFirst());
    }

    @Test void onlyTheNextWarpHasAName() {
        walk(1, 1, 5, 1);
        recorder.used("ETHERWARP_CONDUIT", false, now);
        step(25, 1);
        warp(false);
        step(25, 12);
        var way = shown(secret("item", 26, 70, 12));
        var guide = new RouteGuide();
        assertEquals(List.of("1/1 Item", "Etherwarp"), labels(guide.draw(way, "1/1", at(1.5, 70, 1.5))));
        assertEquals(List.of("1/1 Item", "Warp"), labels(guide.draw(way, "1/1", at(25.5, 70, 1.5))));
        assertEquals(List.of("1/1 Item"), labels(guide.draw(way, "1/1", at(25.5, 70, 12.5))));
    }

    private static List<String> labels(List<Shape> shapes) {
        return shapes.stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }
}
