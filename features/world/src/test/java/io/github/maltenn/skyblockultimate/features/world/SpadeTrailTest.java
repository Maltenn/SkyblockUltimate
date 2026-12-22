package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpadeTrailTest {
    static final Vec3 P = SpadeCurveTest.START, LOOK = new Vec3(0, 0, 1);
    final SpadeTrail.Recent recent = new SpadeTrail.Recent();
    final SpadeTrail trail = new SpadeTrail(new ItemUsed(null, P.add(0, 0, -1), LOOK, 0), null, recent);

    static ParticleSent point(Vec3 p, long time) {
        return new ParticleSent(BurrowParticles.TREASURE, p, LOOK, 2, -.5f, false, time);
    }

    @Test
    void filters() {
        for (float speed : List.of(.01f, Float.NaN))
            assertFalse(trail.accept(new ParticleSent(BurrowParticles.TREASURE, P, LOOK, 2, speed, false, 0)));
        assertFalse(trail.accept(new ParticleSent(BurrowParticles.TREASURE, P, LOOK, 1, -.5f, false, 0)));
        assertFalse(trail.accept(new ParticleSent(BurrowParticles.MOB, P, LOOK, 2, -.5f, false, 0)));
        assertTrue(trail.doubleClick(299));
        assertFalse(trail.doubleClick(301));
        assertFalse(trail.accept(point(P, 1001)));
        assertTrue(trail.accept(point(P, 100)));
        assertFalse(trail.doubleClick(200));
        assertFalse(trail.accept(point(P.add(3.01, 0, 0), 200)));
        assertFalse(trail.accept(point(P.add(2, 0, 0), 401)));
        assertTrue(trail.accept(point(P.add(3, 0, 0), 400)));
        assertTrue(recent.contains(P, 1600));
        assertFalse(recent.contains(P, 1601));
    }

    @Test
    void timeout() {
        for (int i = 0; i <= 10; i++) assertTrue(trail.accept(point(P.add(i, 0, 0), i * 300)));
        assertFalse(trail.accept(point(P.add(11, 0, 0), 3001)));
    }

    @Test
    void interleavedRepeatsAndPreviousRotation() {
        var cast = new SpadeTrail(new ItemUsed(null, P, new Vec3(1, 0, 0), 0), LOOK, recent);
        Vec3 end = P.add(0, 0, 60);
        var points = SpadeCurveTest.sample(new SpadeCurve(P, LOOK), end, 4);
        assertTrue(cast.accept(point(P, 0)));
        assertTrue(cast.accept(point(points.get(1), 100)));
        assertFalse(cast.accept(point(P.add(.009, 0, 0), 110)));
        assertFalse(cast.accept(point(points.get(1), 120)));
        assertEquals(end, cast.predict().stop.centre());
    }
}
