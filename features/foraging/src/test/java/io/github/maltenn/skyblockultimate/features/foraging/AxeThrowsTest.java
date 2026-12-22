package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AxeThrowsTest {
    private final AxeThrows shots = new AxeThrows();
    private final Vec3 p = new Vec3(0, 0, 1), q = p.add(0, 1, 0);

    private void open(long at) {
        shots.open(new AxeThrows.Shot(at, List.of(p), Set.of(p, q), "fig", 6.4, 10, 0));
    }

    private ParticleSent trail(Vec3 where, long now) {
        return new ParticleSent("minecraft:wax_on", where, new Vec3(0, 0, 0), 2, false, now);
    }

    @Test void confirmationAndExpiry() {
        open(0);
        assertTrue(shots.particle(trail(p.add(2, 0, 0), 500)).isEmpty());
        assertTrue(shots.particle(trail(p, 1001)).isEmpty());
        assertTrue(shots.logs().isEmpty());
        shots.expire(3001, 6);
        assertTrue(shots.swing(3001, "throw", 4, 10).isEmpty());
        open(4000);
        assertTrue(shots.particle(trail(q, 4100)).isPresent());
        assertEquals(2, shots.overlap(List.of(p, q)));
        assertFalse(shots.swing(4500, "throw+style", 2, 10).orElseThrow().newlyConfirmed());
        assertEquals(.5, shots.factor());
        assertTrue(shots.expire(10100, 6));
        assertTrue(shots.logs().isEmpty());
    }

    @Test void breakConfirmsAndRemoves() {
        open(0);
        assertTrue(shots.changed(new BlockChanged(AxeSightTest.FIG, "minecraft:air", p, 2999)).isPresent());
        assertEquals(Set.of(q), shots.logs());
        assertFalse(shots.swing(3200, "throw", 5, 10).orElseThrow().newlyConfirmed());
    }

    @Test void medianAndPairOnce() {
        for (double actual : List.of(100., 0., 4., 5., 7., 6.)) {
            open(0);
            assertTrue(shots.swing(1, "style", actual, 10).isEmpty());
            assertTrue(shots.swing(1, "throw", actual, 10).orElseThrow().newlyConfirmed());
            assertTrue(shots.swing(1, "throw", actual, 10).isEmpty());
            if (actual == 100) assertEquals(1.5, shots.factor());
        }
        assertEquals(.5, shots.factor());
        assertEquals("0.05,0.4,0.5,0.7,0.6", shots.save());
    }
}
