package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CrowdGateTest {
    private final CrowdGate gate = new CrowdGate();

    private String at(long ms, int near, boolean fishing, String mode) {
        return gate.update(Instant.ofEpochMilli(ms), near, fishing, mode, 4, 1, 20);
    }

    @Test
    void autoDebouncesAndLingers() {
        assertEquals("off", at(0, 4, false, "auto"));
        assertEquals("off", at(999, 4, false, "auto"));
        assertEquals("crowded", at(1000, 4, false, "auto"));
        assertEquals("fishing", at(1500, 1, true, "auto"));
        assertEquals("fishing", at(2000, 0, true, "auto"));
        assertEquals("fishing", at(21999, 0, false, "auto"));
        assertEquals("off", at(22000, 0, false, "auto"));
    }

    @Test
    void passingHookDoesNotStartOrAccumulateTime() {
        at(0, 1, true, "auto");
        at(500, 0, true, "auto");
        at(1000, 1, true, "auto");
        assertFalse(gate.active());
        assertEquals("fishing", at(2000, 1, true, "auto"));
    }

    @Test
    void modes() {
        at(0, 20, false, "fishing");
        assertEquals("off", at(2000, 20, false, "fishing"));
        at(3000, 1, true, "fishing");
        assertEquals("fishing", at(4000, 1, true, "fishing"));
        assertEquals("off", gate.update(Instant.ofEpochSecond(5), 12, false, "fishing", 4, 1, 0));
        at(6000, 0, false, "always");
        assertEquals("always", at(7000, 0, false, "always"));
        assertTrue(gate.active());
    }
}
