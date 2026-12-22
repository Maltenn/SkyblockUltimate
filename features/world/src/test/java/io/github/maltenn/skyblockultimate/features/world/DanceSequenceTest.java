package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DanceSequenceTest {
    private final DanceSequence dance = new DanceSequence(List.of(), 0);
    private final DanceStep move = new DanceStep(List.of("move"));
    private final DanceStep jump = new DanceStep(List.of("jump"));
    private final DanceStep stand = new DanceStep(List.of("stand"));

    @Test void learningConfirmationAndStableFinish() {
        dance.onStart(0);
        dance.onStep(move, 100);
        dance.onStep(jump, 1100);
        assertEquals(List.of(move, jump), dance.learned());
        assertEquals(DanceSequence.End.RUNNING, dance.timeout(4100));
        assertEquals(DanceSequence.End.STOPPED, dance.timeout(4101));
        dance.onStep(move, 6000);
        assertEquals(List.of(jump), dance.ahead(3));
        assertFalse(dance.onStep(jump, 7000).changed());
        assertEquals(DanceSequence.End.FINISHED, dance.timeout(10001));
        assertEquals(2, dance.attempts());
    }

    @Test void correctionTruncatesTailAndRestartKeepsBest() {
        dance.onStep(move, 0);
        dance.onStep(jump, 1000);
        dance.onStep(stand, 2000);
        assertTrue(dance.onStep(move, 3000).restarted());
        assertEquals(1, dance.index());
        assertEquals(2, dance.attempts());
        assertTrue(dance.onStep(stand, 4000).changed());
        assertEquals(List.of(move, stand), dance.learned());
        assertEquals(3, dance.best());
        assertEquals(DanceSequence.End.STOPPED, dance.timeout(8000));
    }

    /** The live dance opens Move, Move, Move, Move, Sneak (Coleweight data/dance.txt). */
    @Test void openingRepeatsAreNotARestart() {
        var dance = new DanceSequence(List.of(), 0);
        var opening = List.of(move, move, move, move, jump);
        for (int i = 0; i < opening.size(); i++)
            assertFalse(dance.onStep(opening.get(i), i * 1000).restarted());
        assertEquals(opening, dance.learned());
        assertEquals(1, dance.attempts());
        assertTrue(dance.onStep(move, 5000).restarted());
    }

    @Test void expectedFirstActionCanRecur() {
        var known = new DanceSequence(List.of(move, jump, move), 9);
        known.onStep(move, 0);
        known.onStep(jump, 1000);
        assertFalse(known.onStep(move, 2000).restarted());
        assertEquals(3, known.index());
        assertEquals(9, known.best());
    }

    @Test void medianIgnoresOutlierAndForgetsOldTempo() {
        dance.onStep(move, 0);
        dance.onStep(jump, 800);
        dance.onStep(stand, 3000);
        assertEquals(1000, dance.beatMillis());
        dance.onStep(jump, 3800);
        assertEquals(800, dance.beatMillis());
        assertEquals(4600, dance.nextBeatAt());
        for (int i = 1; i <= 8; i++) dance.onStep(stand, 3800 + i * 600);
        assertEquals(600, dance.beatMillis());
    }
}
