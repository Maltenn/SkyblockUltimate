package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class EggTrailTest {
    static final Vec3 EYE = new Vec3(54.5, 69.62, -21.5), NONE = new Vec3(0, 0, 0);
    private static final List<EggSpots.Spot> HUB = EggSpots.bundled().stream().filter(s -> s.island().equals("hub")).toList();

    /** A particle of the flight of {@code steps} steps from one block in front of the eye. */
    static Vec3 flight(Vec3 eye, Vec3 look, Vec3 end, double steps, int index) {
        return new SpadeCurve(eye.add(look.x(), look.y(), look.z()), look).at(end, index / steps);
    }

    static ParticleSent sent(Vec3 at, long now) { return new ParticleSent(EggTrail.PARTICLE, at, NONE, 1, 0f, false, now); }

    static Vec3 middle(EggSpots.Spot s) { return s.point().add(.5, .5, .5); }
    private static EggSpots.Spot spot(int x, int y, int z, String name) { return new EggSpots.Spot("hub", x, y, z, name, false); }

    private static double steps(Vec3 end) { return EYE.distanceTo(end) / 1.5; }
    private static Vec3 look(Vec3 end) {
        double length = EYE.distanceTo(end);
        // Not straight at it: the curve bends there by itself.
        double x = (end.x() - EYE.x()) / length + .4, y = (end.y() - EYE.y()) / length - .2, z = (end.z() - EYE.z()) / length;
        double l = Math.sqrt(x * x + y * y + z * z);
        return new Vec3(x / l, y / l, z / l);
    }

    private static EggTrail fly(Vec3 end, int count, double scatter) {
        var trail = new EggTrail(EYE, 1000);
        var random = new Random(7);
        for (int i = 0; i < count; i++) {
            Vec3 p = flight(EYE, look(end), end, steps(end), i).add(random.nextGaussian() * scatter,
                    random.nextGaussian() * scatter, random.nextGaussian() * scatter);
            assertTrue(trail.accept(sent(p, 1050 + i * 50), List.of()));
        }
        return trail;
    }

    @Test void aFewParticlesNameEveryHubPlace() {
        for (var spot : HUB) {
            Vec3 end = middle(spot);
            assertNull(fly(end, 5, 0).guess("hub", HUB));
            assertEquals(new EggTrail.Guess(List.of(spot), true, true), fly(end, 8, 0).guess("hub", HUB), spot.name());
        }
    }

    @Test void scatterIsUnsureFirstAndSettlesAsTheTrailGrows() {
        var spot = HUB.stream().filter(s -> s.name().equals("Castle")).findFirst().orElseThrow();
        Vec3 end = middle(spot);
        var early = fly(end, 12, .05).guess("hub", HUB);
        assertTrue(early == null || !early.sure());
        assertEquals(new EggTrail.Guess(List.of(spot), true, true), fly(end, 98, .05).guess("hub", HUB));
    }

    @Test void twoPlacesThatBothFit() {
        var a = spot(0, 70, 0, "A");
        var b = spot(6, 70, 0, "B");
        var both = fly(new Vec3(3.2, 70.5, .5), 15, 0).guess("hub", List.of(b, a));
        assertEquals(new EggTrail.Guess(List.of(a, b), false, true), both);
        assertEquals(new EggTrail.Guess(List.of(a), true, true), fly(middle(a), 15, 0).guess("hub", List.of(b, a)));
    }

    @Test void aPlaceThatIsNotOnTheList() {
        Vec3 end = new Vec3(10.5, 80.5, -60.5);
        assertNull(fly(end, 8, 0).guess("hub", List.of()));
        assertEquals(new EggTrail.Guess(List.of(new EggSpots.Spot("hub", 10, 80, -61, "", true)), false, false),
                fly(end, 12, 0).guess("hub", List.of()));
        assertNull(fly(end, 12, .1).guess("hub", List.of()), "too vague to name a place");
    }

    /** What SkyHanni special-cases: repeats, also A, B, A, B, jumps over 3 blocks and a bobber's particles. */
    @Test void repeatsJumpsAndOtherParticles() {
        var spot = HUB.getFirst();
        Vec3 end = middle(spot), look = look(end);
        double steps = steps(end);
        var trail = new EggTrail(EYE, 1000);
        // Beside the player, but no part of the flight.
        assertTrue(trail.accept(sent(EYE.add(-2.5 * look.x(), -2.5 * look.y(), -2.5 * look.z()), 1010), List.of()));
        for (int i = 0; i < 12; i++) {
            Vec3 p = flight(EYE, look, end, steps, i);
            long now = 1050 + i * 50;
            assertTrue(trail.accept(sent(p, now), List.of(EYE.add(20, 0, 0))));
            assertFalse(trail.accept(sent(p, now), List.of()));
            if (i > 0) assertFalse(trail.accept(sent(flight(EYE, look, end, steps, i - 1), now), List.of()));
            if (i > 0) assertFalse(trail.accept(sent(p.add(4, 0, 0), now), List.of()));
            Vec3 beside = p.add(.5, .5, 0);
            assertFalse(trail.accept(sent(beside, now), List.of(beside.add(0, .2, 0))), "at a bobber");
            assertFalse(trail.accept(new ParticleSent(EggTrail.PARTICLE, beside, NONE, 2, 0f, false, now), List.of()));
            assertFalse(trail.accept(new ParticleSent(EggTrail.PARTICLE, beside, NONE, 1, 1f, false, now), List.of()));
            assertFalse(trail.accept(new ParticleSent("minecraft:crit", beside, NONE, 1, 0f, false, now), List.of()));
        }
        assertEquals(new EggTrail.Guess(List.of(spot), true, true), trail.guess("hub", HUB));
    }

    @Test void timesOfACast() {
        var trail = new EggTrail(EYE, 1000);
        assertFalse(trail.accept(sent(EYE, 999), List.of()));
        assertFalse(trail.accept(sent(EYE.add(6, 0, 0), 1000), List.of()), "somebody else's trail");
        assertFalse(trail.flying(1200));
        assertFalse(trail.finished(5999));
        assertTrue(trail.finished(6000));
        assertTrue(trail.accept(sent(EYE, 1100), List.of()));
        assertTrue(trail.flying(2099));
        assertTrue(trail.finished(2100));
        assertFalse(trail.accept(sent(EYE.add(1, 0, 0), 6001), List.of()));
    }
}
