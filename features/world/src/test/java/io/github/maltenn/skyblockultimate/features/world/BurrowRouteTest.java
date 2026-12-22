package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.List;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.features.world.BurrowRoute.Plan;
import io.github.maltenn.skyblockultimate.features.world.BurrowRoute.Rules;
import io.github.maltenn.skyblockultimate.features.world.HubLandings.Landing;
import java.util.ArrayList;
import java.util.Random;

class BurrowRouteTest {
    private final BurrowRoute route = new BurrowRoute();
    private final boolean[] ends = new boolean[65];
    private final Rules rules = new Rules(true, 100, 60, 10, 10, true, 30);
    private final Vec3 origin = new Vec3(0, 0, 0);

    private Burrow at(int x) {
        return new Burrow("b" + x, x, 0, 0, BurrowKind.UNKNOWN, new Vec3(x, 0, 0), 0, 0);
    }

    private Plan plan(List<Burrow> stops, Landing... warps) {
        return route.plan(stops, ends, 0, origin, List.of(warps), rules, false);
    }

    @Test void clusterBeforeIsolatedStop() {
        assertEquals(List.of(at(40), at(41), at(42), at(-30)),
                plan(List.of(at(-30), at(40), at(42), at(41))).order());
    }

    private double brute(List<Burrow> stops, Vec3 from, int remaining) {
        if (remaining == 0) return 0;
        double best = Double.POSITIVE_INFINITY;
        for (int bits = remaining; bits != 0; bits &= bits - 1) {
            int i = Integer.numberOfTrailingZeros(bits);
            Vec3 to = stops.get(i).centre();
            best = Math.min(best, Integer.bitCount(remaining) * from.distanceTo(to)
                    + brute(stops, to, remaining ^ (1 << i)));
        }
        return best;
    }

    private List<Burrow> sample(Random random, int n) {
        var stops = new ArrayList<Burrow>();
        for (int i = 0; i < n; i++) {
            int x = random.nextInt(500), z = random.nextInt(500);
            stops.add(new Burrow("b" + i, x, 0, z, BurrowKind.START, new Vec3(x, 0, z), 0, 0));
        }
        return stops;
    }

    @Test void exactAgainstAllPermutations() {
        var random = new Random(405);
        for (int i = 0; i < 15; i++) {
            route.reset();
            var stops = sample(random, 7);
            double total = 0;
            Vec3 from = origin;
            int remaining = stops.size();
            for (Burrow b : plan(stops).order()) {
                total += remaining-- * from.distanceTo(b.centre());
                from = b.centre();
            }
            assertEquals(brute(stops, origin, 127), total, 1e-7);
        }
    }

    private Burrow challenge(int old, int challenger) {
        route.reset();
        plan(List.of(at(old), at(600)));
        return plan(List.of(at(old), at(challenger))).order().getFirst();
    }

    @Test void bothMarginsAndRemoval() {
        assertEquals(at(200), challenge(200, 184));
        assertEquals(at(30), challenge(30, 24));
        assertEquals(at(110), challenge(130, 110));
        assertEquals(at(11), plan(List.of(at(11), at(200))).order().getFirst());
    }

    @Test void heldFirstDoesNotFreezeTail() {
        plan(List.of(at(30), at(90)));
        assertEquals(List.of(at(30), at(24), at(90)), plan(List.of(at(24), at(90), at(30))).order());
    }

    @Test void accessAliasesAndOverrides() {
        var book = LandingBook.decode("castle LOCKED;da 4 5 6 1");
        var list = HubLandings.usable("castle,wiz,da,crypts", book);
        assertEquals(List.of("wizard_tower", "da", "crypt"), list.stream().map(Landing::id).toList());
        assertEquals(new Vec3(4.5, 5.5, 6.5), list.get(1).point());
        assertEquals(10, list.getLast().extra());
        book.manual("da 10 11 12");
        assertEquals(10.5, HubLandings.usable("da", book).getFirst().point().x());
        var castle = HubLandings.usable("castle", new LandingBook()).getFirst();
        assertEquals("castle", plan(List.of(at(-250), at(-255)), castle).firstWarp());
    }

    @Test void warpMarginsAndMinimum() {
        var stops = List.of(at(300), at(301));
        var castle = new Landing("castle", new Vec3(270, 0, 0), 0);
        assertEquals("castle", plan(stops, castle).firstWarp());
        assertEquals("castle", plan(stops, castle, new Landing("da", new Vec3(276, 0, 0), 0)).firstWarp());
        var da = new Landing("da", new Vec3(300, 0, 0), 0);
        assertEquals("da", plan(stops, castle, da).firstWarp());
        assertEquals(101, plan(stops, castle, da).length());
        var cheap = new Rules(true, 0, 60, 10, 10, false, 30);
        assertNull(route.plan(List.of(at(59), at(60)), ends, 0, origin,
                List.of(new Landing("da", at(60).centre(), 0)), cheap, false).firstWarp());
    }

    @Test void endDeferralRespectsExtraDistance() {
        ends[0] = true;
        assertEquals(at(39), plan(List.of(at(10), at(39))).order().getFirst());
        route.reset();
        assertEquals(at(10), plan(List.of(at(10), at(41))).order().getFirst());
    }

    @Test void uncertaintyAndWarpOnLaterLeg() {
        var guess = new Burrow("guess", 300, 0, 0, BurrowKind.GUESS, at(300).centre(), 0, 0);
        var p = route.plan(List.of(at(5), guess), ends, 12, origin,
                List.of(new Landing("da", guess.centre(), 0)), rules, false);
        assertNull(p.firstWarp());
        assertEquals(117, p.length());
    }

    @Test void nearestPreservesOldOrder() {
        var stops = List.of(at(-30), at(40), at(41), at(42));
        assertEquals(BurrowOrder.order(stops, origin, null, 4),
                route.plan(stops, ends, 0, origin, List.of(), rules, true).order());
    }

    @Test void fastCastleAndSecondsMargins() {
        var stops = List.of(at(80), at(81));
        var castle = new Landing("castle", at(80).centre(), 0);
        assertNull(plan(stops, castle).firstWarp());
        route.reset();
        var costs = new TravelTimes();
        var timed = new Rules(true, 100, 60, 10, 10, false, 30, costs, 60, 180);
        var p = route.plan(stops, ends, 0, origin, List.of(castle), timed, false);
        assertNull(p.firstWarp());
        for (int i = 0; i < 7; i++) costs.learnWarp("castle", 1, origin, origin);
        p = route.plan(stops, ends, 0, origin, List.of(castle), timed, false);
        assertEquals("castle", p.firstWarp());
        assertEquals(1.11, p.firstLegCost(), 1e-8);
        assertFalse(timed.wins(.45, .51));
        assertFalse(timed.wins(1.91, 2));
        assertTrue(timed.wins(1.79, 2));
    }

    @Test void oldStopWinsTieAfterGrace() {
        var fresh = new Burrow("fresh", 40, 0, 0, BurrowKind.UNKNOWN, at(40).centre(), 240000, 240000);
        var stops = List.of(fresh, at(-40));
        var timed = new Rules(true, 100, 60, 10, 10, false, 30, new TravelTimes(), 60, 180);
        assertEquals(fresh, route.plan(stops, ends, 0, origin, List.of(), timed, false, 59000).order().getFirst());
        assertEquals(at(-40), route.plan(stops, ends, 0, origin, List.of(), timed, false, 240000).order().getFirst());
    }

    @Test void timedSearchKeepsCandidateCount() {
        for (int n : new int[]{10, 30}) {
            var stops = sample(new Random(405), n);
            route.reset();
            plan(stops);
            int before = route.operations();
            route.reset();
            var timed = new Rules(true, 100, 60, 10, 10, false, 30, new TravelTimes(), 60, 180);
            route.plan(stops, ends, 0, origin, List.of(), timed, false);
            assertEquals(before, route.operations(), before * .1);
        }
    }

    @Test void boundedSearchAndReuse() {
        for (int n : new int[]{10, 30}) {
            route.reset();
            var stops = sample(new Random(405), n);
            var p = plan(stops);
            assertEquals(n, p.order().stream().distinct().count());
            int candidates = n * (n - 1) + (n - 1) * (n - 2) / 2;
            assertTrue(route.operations() > 0 && route.operations() <= 3 * candidates);
            for (int i = 1; i <= 9; i++) {
                assertSame(p, route.plan(stops, ends, 0, new Vec3(i * .3, 0, 0), List.of(), rules, false));
                assertEquals(0, route.operations());
            }
            assertNotSame(p, route.plan(stops, ends, 0, new Vec3(3, 0, 0), List.of(), rules, false));
            assertTrue(route.operations() <= 6 * candidates);
        }
    }
}
