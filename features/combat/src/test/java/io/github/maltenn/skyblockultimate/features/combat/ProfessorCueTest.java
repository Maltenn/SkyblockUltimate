package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProfessorCueTest {
    @Test
    void countsTenthsAndFiresOnce() {
        var cue = new ProfessorCue();
        assertFalse(cue.active(0));
        cue.start(100, 6000);
        assertEquals(60, cue.secondsLeft(100));
        assertEquals(21, cue.secondsLeft(4001));
        assertEquals(1, cue.secondsLeft(6099));
        assertFalse(cue.due(6099));
        assertEquals(0, cue.secondsLeft(6100));
        assertTrue(cue.due(6100));
        assertFalse(cue.due(6101));
        assertTrue(cue.active(9099));
        assertFalse(cue.active(9100));
        cue.start(10000, 0);
        cue.clear();
        assertFalse(cue.active(10000));
        assertFalse(cue.due(10000));
    }
}
