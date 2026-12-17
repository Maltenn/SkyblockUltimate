package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class HeadAimTest {
    private static final Vec3 EYE = new Vec3(0, 1.62, 0);

    @Test
    void axes() {
        var left = HeadAim.from(EYE, new Look(0, 0), EYE.add(4, 0, 0));
        assertEquals(-90, left.yaw());
        assertEquals(90, left.error());
        assertEquals("left", HeadAim.direction(left.yaw(), left.pitch()));
        for (int pitch : new int[]{0, 30, -30}) {
            var aim = HeadAim.from(EYE, new Look(0, pitch), EYE.add(0, 0, 4));
            assertEquals(pitch == 0 ? "on" : pitch > 0 ? "up" : "down",
                    HeadAim.direction(aim.yaw(), aim.pitch()));
        }
    }

    @Test
    void shortestTurnAndApparentSize() {
        var turn = HeadAim.from(EYE, new Look(179, 0), EYE.add(.01, 0, -1));
        assertEquals(1.57, turn.yaw(), .01);
        assertEquals("right", HeadAim.direction(turn.yaw(), turn.pitch()));
        assertTrue(HeadAim.onTarget(4, 3, 0));
        assertFalse(HeadAim.onTarget(4, 10, 0));
        assertTrue(HeadAim.onTarget(4, 10, 3));
    }
}
