package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ClutterGateTest {
    private final ClutterGate gate = new ClutterGate();

    private String at(long ms, int near, boolean fishing, String mode) {
        return gate.update(Instant.ofEpochMilli(ms), near, fishing, mode, 4, 1, 20);
    }

    @Test
    void aCrowdDebouncesAndLingers() {
        assertEquals("off", at(0, 4, false, "crowd"));
        assertTrue(gate.waiting());
        assertEquals("off", at(999, 4, false, "crowd"));
        assertEquals("crowded", at(1000, 4, false, "crowd"));
        assertFalse(gate.waiting());
        assertEquals("fishing", at(1500, 1, true, "crowd"));
        assertEquals("fishing", at(2000, 0, true, "crowd"));
        assertEquals("fishing", at(21999, 0, false, "crowd"));
        assertEquals("off", at(22000, 0, false, "crowd"));
    }

    @Test
    void somebodyWalkingByDoesNotStartOrAccumulateTime() {
        at(0, 4, false, "crowd");
        at(500, 0, false, "crowd");
        at(1000, 4, false, "crowd");
        assertFalse(gate.active());
        assertEquals("crowded", at(2000, 4, false, "crowd"));
    }

    @Test
    void modes() {
        assertEquals("off", at(0, 20, false, "fishing"));
        assertEquals("off", at(2000, 20, false, "fishing"));
        assertEquals("off", at(2500, 0, true, "fishing"), "one bobber was asked for");
        assertEquals("fishing", at(3000, 1, true, "fishing"), "a cast counts at once");
        assertEquals("off", gate.update(Instant.ofEpochSecond(5), 12, false, "fishing", 4, 1, 0));
        assertEquals("fishing", gate.update(Instant.ofEpochSecond(6), 0, true, "fishing", 4, 0, 0));
        assertEquals("off", gate.update(Instant.ofEpochSecond(7), 0, false, "fishing", 4, 0, 0));
        assertEquals("always", at(8000, 0, false, "always"));
        assertTrue(gate.active());
    }
}
