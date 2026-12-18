package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GreenhouseClockTest {
    @Test
    void countdownAndRearm() {
        var clock = new GreenhouseClock();
        assertTrue(clock.left(0).isEmpty());
        assertTrue(clock.read(0, 20));
        assertFalse(clock.read(5000, 20));
        assertEquals(1, clock.left(24999).orElseThrow());
        assertFalse(clock.takeAlert(24999));
        assertTrue(clock.takeAlert(25000));
        assertFalse(clock.takeAlert(26000));
        assertEquals(0, clock.left(27000).orElseThrow());
        assertTrue(clock.read(27000, 20));
        assertTrue(clock.takeAlert(47000));
        assertFalse(clock.stale(3647000, 1));
        assertTrue(clock.stale(3647001, 1));
    }

    @Test
    void restoresBothLabels() {
        var clock = new GreenhouseClock();
        clock.read(0, 20);
        assertTrue(clock.takeAlert(20000));
        var labels = clock.labels();
        var restored = new GreenhouseClock();
        restored.restore(labels.get("next_stage_at"), labels.get("notified"));
        assertEquals(labels, restored.labels());
        assertFalse(restored.takeAlert(21000));
        restored.restore("bad", "false");
        assertTrue(restored.left(0).isEmpty());
    }
}
