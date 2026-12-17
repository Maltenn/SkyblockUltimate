package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KeyGateTest {
    @Test
    void rejectedPressDoesNotExtendTheGap() {
        var gate = new KeyGate(() -> 300);
        assertTrue(gate.allow(0));
        assertFalse(gate.allow(299));
        assertTrue(gate.allow(300));
        assertTrue(gate.allow(20));
        assertFalse(gate.allow(21));
    }

    @Test
    void zeroGapAllowsEachTick() {
        var gate = new KeyGate(() -> 0);
        assertTrue(gate.allow(1));
        assertTrue(gate.allow(1));
    }
}
