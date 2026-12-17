package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TrailSolverTest {
    private final TrailSolver trail = new TrailSolver();
    private final PlotGrid grid = new PlotGrid();
    private final Vec3 player = new Vec3(80, 68, 0);

    private void points(double noise) {
        for (int i = 1; i <= 10; i++) {
            trail.accept(new ParticleSeen("test", player.add(1.2 * i, 0, noise * (i % 2)), i), player);
        }
    }

    @Test
    void spotAndSnap() {
        points(0);
        assertFalse(trail.ended(409));
        assertTrue(trail.ended(410));
        var spot = trail.finish(grid, Set.of("3"), List.of()).orElseThrow();
        assertEquals(player.add(12, 0, 0), spot.point());
        assertFalse(spot.plotOnly());
        points(0.5);
        Vec3 pest = player.add(17, 0, 0);
        var snapped = trail.finish(grid, Set.of("3"), List.of(pest)).orElseThrow();
        assertEquals(pest, snapped.point());
        assertTrue(snapped.error() > spot.error());
    }

    @Test
    void firstInfestedPlotOnRay() {
        Vec3 barn = new Vec3(0, 71, 0);
        assertFalse(trail.accept(new ParticleSeen("test", barn.add(8, 0, 0), 0), barn));
        assertTrue(trail.accept(new ParticleSeen("test", barn.add(2, 0, 0), 1), barn));
        trail.accept(new ParticleSeen("test", barn.add(2, 0, 10), 2), barn);
        trail.accept(new ParticleSeen("test", barn.add(5, 0, 0), 3), barn);
        var guess = trail.finish(grid, Set.of("11", "2"), List.of()).orElseThrow();
        assertTrue(guess.plotOnly());
        assertEquals("11", guess.plot());
        assertEquals(new Vec3(192, 71, 0), guess.point());
    }
}
