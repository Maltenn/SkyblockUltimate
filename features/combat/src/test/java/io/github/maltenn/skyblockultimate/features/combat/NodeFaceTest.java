package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.NodeFace.Face.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class NodeFaceTest {
    private void hit(double x, double y, double z, NodeFace.Face face) {
        assertEquals(new NodeFace.Hit(-2, -2, -2, face), NodeFace.of(new Vec3(x, y, z)).orElseThrow());
    }

    @Test
    void facesPriorityAndTolerance() {
        hit(-1.75, -.75, -1.75, UP);
        hit(-1.5, -2.25, -1.5, DOWN);
        hit(-.75, -1.5, -1.75, EAST);
        hit(-2.25, -1.5, -1.5, WEST);
        hit(-1.5, -1.5, -.75, SOUTH);
        hit(-1.5, -1.5, -2.25, NORTH);
        for (double y : new double[]{.25 - 1e-7, .25 + 1e-7}) {
            assertTrue(NodeFace.of(new Vec3(.5, y, .5)).isPresent());
        }
        assertTrue(NodeFace.of(new Vec3(.26, .5, .5)).isEmpty());
    }
}
