package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PuzzlerSolverTest {
    @Test
    void skyblockerExample() {
        var answer = PuzzlerSolver.solve("◀▲◀▲▲▶▶◀▲▼").orElseThrow();
        assertEquals(182, answer.x());
        assertEquals(195, answer.y());
        assertEquals(138, answer.z());
        assertEquals(1, answer.east());
        assertEquals(3, answer.south());
        assertEquals(10, answer.path().size());
        assertEquals(new PuzzlerSolver.Step(182, 135), answer.path().getFirst());
        assertEquals(new PuzzlerSolver.Step(182, 138), answer.path().getLast());
    }

    @Test
    void directionsFacingSouth() {
        assertEquals(136, PuzzlerSolver.solve("▲").orElseThrow().z());
        assertEquals(134, PuzzlerSolver.solve("▼").orElseThrow().z());
        assertEquals(182, PuzzlerSolver.solve("◀").orElseThrow().x());
        assertEquals(180, PuzzlerSolver.solve("▶").orElseThrow().x());
    }

    @Test
    void cancellationAndOffsets() {
        var answer = PuzzlerSolver.solve("▲▼".repeat(5)).orElseThrow();
        assertEquals(181, answer.x());
        assertEquals(135, answer.z());
        assertEquals("at the start", PuzzlerSolver.offsetText(answer.east(), answer.south()));
        assertEquals("1 east, 3 south", PuzzlerSolver.offsetText(1, 3));
        assertEquals("2 west", PuzzlerSolver.offsetText(-2, 0));
        assertEquals("4 north", PuzzlerSolver.offsetText(0, -4));
        assertEquals("2 west, 4 north", PuzzlerSolver.offsetText(-2, -4));
    }

    @Test
    void rejectsInvalidInput() {
        assertTrue(PuzzlerSolver.solve(null).isEmpty());
        assertTrue(PuzzlerSolver.solve(" ").isEmpty());
        assertTrue(PuzzlerSolver.solve("◀x").isEmpty());
    }
}
