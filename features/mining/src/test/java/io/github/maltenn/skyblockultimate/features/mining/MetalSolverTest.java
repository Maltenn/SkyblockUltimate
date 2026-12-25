package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetalSolverTest {
    private static final Vec3 TARGET = new Vec3(500, 100, 450);
    private final MetalSolver solver = new MetalSolver();

    @Test
    void spreadReadingsLocateLowerChestEvenRounded() {
        for (boolean round : List.of(false, true)) {
            var search = new MetalSolver();
            for (Vec3 p : List.of(TARGET.add(42.3, 0, 0), TARGET.add(0, 0, 30), TARGET.add(0.2, 6.24, 0.4))) {
                double d = p.distanceTo(TARGET);
                search.add(p, round ? Math.round(d * 10) / 10.0 : d, List.of());
            }
            assertTrue(search.solved());
            assertEquals(1, search.count());
            assertEquals(TARGET, search.best());
            assertEquals(0, search.error());
        }
    }

    @Test
    void ambiguousThirdReadingKeepsBothDepths() {
        solver.add(TARGET.add(42.3, 0, 0), 42.3, List.of());
        solver.add(TARGET.add(0, 0, 30), 30, List.of());
        Vec3 third = TARGET.add(0.2, 5, 0.4);
        solver.add(third, third.distanceTo(TARGET), List.of());
        assertFalse(solver.solved());
        assertEquals(2, solver.count());
    }

    @Test
    void earlyOutlierRecoveredOnlyWhenEnoughEvidenceArrives() {
        solver.add(TARGET, 1, List.of());
        solver.add(TARGET, 0, List.of());
        assertFalse(solver.solved());
        assertEquals(0, solver.count());
        solver.add(TARGET.add(10, 0, 0), 10, List.of());
        solver.add(TARGET.add(0, 0, 10), 10, List.of());
        solver.add(TARGET.add(0, 5, 0), 5, List.of());
        assertTrue(solver.solved());
        assertEquals(TARGET, solver.best());
    }

    @Test
    void farContradictionStartsFresh() {
        solver.add(TARGET, 1, List.of());
        assertTrue(solver.add(TARGET, 42, List.of()));
        assertEquals(1, solver.readings());
        assertTrue(solver.count() > 10);
    }

    @Test
    void verticalMoveSplitsMirrors() {
        Vec3 p = new Vec3(-10, 100, -40);
        solver.add(p, 1, List.of());
        solver.add(p.add(0.7, 0, 0.7), 1.4, List.of());
        assertEquals(2, solver.count());
        assertFalse(solver.solved());
        assertEquals("Move 8 m up", solver.hint());
    }

    @Test
    void nearbyPairIsASolutionWithRadius() {
        solver.add(TARGET.add(0.45, 0, 0), 0.45, List.of());
        assertTrue(solver.solved());
        assertEquals(TARGET, solver.best());
        assertEquals(2, solver.count());
        assertEquals(1, solver.error());
    }

    @Test
    void maximumShellIsBounded() {
        assertTimeout(Duration.ofSeconds(1), () -> {
            solver.add(new Vec3(500.2, 100.7, 400.3), 150, List.of());
            assertTrue(solver.count() > 50000 && solver.count() < 120000);
            assertTrue(solver.hint().startsWith("Move 8 m "));
        });
    }
}
