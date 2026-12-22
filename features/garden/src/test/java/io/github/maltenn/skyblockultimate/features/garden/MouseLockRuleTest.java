package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;
import org.junit.jupiter.api.Test;

class MouseLockRuleTest {
    @Test
    void scopePrecedenceAndAxes() {
        assertEquals(new MouseLockRule(Lock.NONE, "island"),
                MouseLockRule.decide(true, true, true, true, false, "both", true));
        assertEquals(new MouseLockRule(new Lock(true, false, false), "manual"),
                MouseLockRule.decide(true, false, false, false, true, "yaw", false));
        assertEquals(new MouseLockRule(new Lock(false, true, true), "manual"),
                MouseLockRule.decide(true, true, true, true, true, "pitch", true));
        for (int bits = 0; bits < 8; bits++) {
            var result = MouseLockRule.decide(false, (bits & 1) != 0, (bits & 2) != 0,
                    (bits & 4) != 0, true, "both", true);
            assertEquals(bits == 7 ? new MouseLockRule(new Lock(true, true, true), "auto")
                    : new MouseLockRule(Lock.NONE, "tool"), result);
        }
    }
}
