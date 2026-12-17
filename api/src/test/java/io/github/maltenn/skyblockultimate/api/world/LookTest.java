package io.github.maltenn.skyblockultimate.api.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LookTest {
    @Test
    void clientDegrees() {
        assertEquals(-170, new Look(190, 90).yaw());
        assertEquals(-180, new Look(-180, -90).yaw());
        assertEquals(170, new Look(-550, 0).yaw());
        assertThrows(IllegalArgumentException.class, () -> new Look(0, 91));
        assertThrows(IllegalArgumentException.class, () -> new Look(Float.NaN, 0));
    }
}
