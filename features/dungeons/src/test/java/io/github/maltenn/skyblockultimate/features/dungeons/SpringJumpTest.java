package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpringJumpTest {
    private static Optional<Vec3> feet(double y) { return Optional.of(new Vec3(0, y, 0)); }

    @Test
    void peakAndFall() {
        var jump = new SpringJump(feet(64), 0);
        jump.sample(feet(70), 50);
        jump.sample(feet(82.46), 100);
        jump.sample(feet(81.47), 150);
        assertFalse(jump.done());
        jump.sample(feet(81.46), 200);
        assertTrue(jump.done());
        assertEquals(185, jump.tenths());
    }

    @Test
    void timeoutAndBlocked() {
        var jump = new SpringJump(feet(1), 50);
        jump.sample(feet(2), 3049);
        assertFalse(jump.done());
        jump.sample(feet(2), 3050);
        assertTrue(jump.done());
        assertEquals(10, jump.tenths());
        var blocked = new SpringJump(feet(0), 0);
        blocked.sample(feet(.99), 3000);
        assertEquals(0, blocked.tenths());
    }

    @Test
    void missingFeet() {
        var jump = new SpringJump(Optional.empty(), 0);
        jump.sample(feet(42), 3000);
        assertEquals(0, jump.tenths());
        jump = new SpringJump(feet(2), 0);
        jump.sample(feet(10), 100);
        jump.sample(Optional.empty(), 200);
        assertTrue(jump.done());
        assertEquals(0, jump.tenths());
    }
}
