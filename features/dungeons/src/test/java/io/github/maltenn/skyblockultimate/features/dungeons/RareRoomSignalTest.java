package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RareRoomSignalTest {
    private final RareRoomSignal signal = new RareRoomSignal();

    private boolean elapsed(int seconds) {
        return signal.sidebar(List.of("The Catacombs (F7)", "Time Elapsed: " + seconds + "s"));
    }

    @Test
    void beforeTimerAndFirstFloorAreOneRun() {
        assertTrue(signal.fire(5));
        assertEquals("", signal.floor());
        assertEquals(0, signal.seconds());
        assertFalse(elapsed(30));
        assertFalse(signal.fire(5));
    }

    @Test
    void delayedWidgetAndRepeatedCount() {
        elapsed(30);
        assertTrue(signal.fire(5));
        assertFalse(signal.fire(5));
    }

    @Test
    void countCanGrow() {
        elapsed(20);
        assertFalse(signal.fire(4));
        elapsed(50);
        assertTrue(signal.fire(5));
        assertFalse(signal.fire(6));
    }

    @Test
    void inclusiveDeadlineAndTimerRollback() {
        elapsed(60);
        assertTrue(signal.fire(6));
        assertTrue(elapsed(10));
        assertTrue(signal.fire(5));
    }

    @Test
    void tooLateEvenIfTimerDisappears() {
        elapsed(20);
        elapsed(61);
        assertFalse(signal.fire(5));
        signal.sidebar(List.of("The Catacombs (F7)"));
        assertFalse(signal.fire(5));
    }

    @Test
    void lateJoinIsBaselineUntilNewFloor() {
        assertTrue(elapsed(300));
        assertTrue(signal.done());
        assertFalse(signal.fire(5));
        assertTrue(signal.sidebar(List.of("The Catacombs (M7)", "Time Elapsed: 30s")));
        assertTrue(signal.fire(5));
    }

    @Test
    void missingMalformedAndOverflowCounts() {
        for (String line : List.of("", "Puzzles: (?)", "Puzzles: (999999999999)")) {
            PuzzleBoard.declared(List.of(line)).ifPresent(signal::fire);
            assertFalse(signal.done());
        }
    }
}
