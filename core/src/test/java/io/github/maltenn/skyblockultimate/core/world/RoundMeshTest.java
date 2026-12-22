package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class RoundMeshTest {
    @Test
    void everyPointSitsOnTheUnitBallAndLinesClose() {
        for (int i = 0; i <= RoundMesh.segments(); i++) {
            assertEquals(1, Math.hypot(RoundMesh.edgeX(i), RoundMesh.edgeZ(i)), 1e-9);
        }
        assertEquals(RoundMesh.edgeX(0), RoundMesh.edgeX(RoundMesh.segments()));
        double top = 0;
        for (int l = 0; l < RoundMesh.loops(); l++) {
            double[] loop = RoundMesh.loop(l);
            assertEquals((RoundMesh.segments() + 1) * 3, loop.length);
            for (int i = 0; i < loop.length; i += 3) {
                assertEquals(1, loop[i] * loop[i] + loop[i + 1] * loop[i + 1] + loop[i + 2] * loop[i + 2], 1e-9);
                top = Math.max(top, loop[i + 1]);
            }
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(loop[axis], loop[loop.length - 3 + axis], 1e-9);
            }
        }
        assertEquals(1, top, 1e-9, "the lines meet at the poles");
    }

    @Test
    void refusesARadiusThatCannotBeDrawn() {
        for (double radius : new double[] {0, -1, Double.NaN, 65}) {
            assertThrows(IllegalArgumentException.class, () -> new Shape.Round(new Vec3(0, 0, 0), radius, -1, false));
        }
    }
}
