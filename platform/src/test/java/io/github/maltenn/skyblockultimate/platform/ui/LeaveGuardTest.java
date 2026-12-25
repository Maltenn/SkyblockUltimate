package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LeaveGuardTest {
    @Test
    void theSecondClickLeavesButNotADoubleClick() {
        var presses = new LeaveGuard.Presses();
        assertFalse(presses.waiting(10));
        assertFalse(presses.pass(10));
        assertFalse(presses.pass(200));
        assertTrue(presses.waiting(1_000));
        assertTrue(presses.pass(1_000));
    }

    @Test
    void aKeyHeldDownIsOnePress() {
        var presses = new LeaveGuard.Presses();
        assertFalse(presses.passKey(0));
        for (int at = 500; at < 8_000; at += 33) assertFalse(presses.passKey(at));
        presses.released();
        assertFalse(presses.passKey(9_000));
        presses.released();
        assertTrue(presses.passKey(10_000));
    }

    @Test
    void aFirstClickIsForgotten() {
        var presses = new LeaveGuard.Presses();
        assertFalse(presses.pass(10));
        assertFalse(presses.waiting(6_010));
        assertFalse(presses.pass(6_010));
        assertTrue(presses.pass(7_000));
    }

    @Test
    void aClockBelowZeroStillLetsTheSecondClickLeave() {
        var presses = new LeaveGuard.Presses();
        long start = -9_000_000_000L;
        assertFalse(presses.waiting(start));
        assertFalse(presses.pass(start));
        assertTrue(presses.waiting(start + 1_000));
        assertTrue(presses.pass(start + 1_000));
    }
}
