package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class FlatTextTest {
    /** Lying on its back, its top towards south (+z). */
    private static final Matrix4f SOUTH = new Matrix4f().rotateX((float) Math.PI / 2);

    private static void points(double x, double z, Vec3 top) {
        assertEquals(x, top.x(), 1e-5);
        assertEquals(z, top.z(), 1e-5);
    }

    @Test void theShapeAloneCanPointTheWay() {
        points(0, 1, FlatText.top(SOUTH, true, 0, 0));
        points(1, 0, FlatText.top(new Matrix4f().rotateY((float) Math.PI / 2).rotateX((float) Math.PI / 2), true, 0, 0));
    }

    @Test void theEntityTurnsItToo() {
        // A yaw of 90 degrees faces west in this game.
        points(-1, 0, FlatText.top(SOUTH, true, 90, 0));
        points(0, 1, FlatText.top(SOUTH, false, 90, 0));
        points(0, 1, FlatText.top(new Matrix4f(), true, 0, 90));
    }

    @Test void theSizeOfTheTextDoesNotMatter() {
        points(0, 1, FlatText.top(new Matrix4f(SOUTH).scale(.2f), true, 0, 0));
        points(0, 1, FlatText.top(new Matrix4f().translate(3, 4, 5).mul(SOUTH), true, 0, 0));
    }

    @Test void standingTextsAreNoArrows() {
        assertNull(FlatText.top(new Matrix4f(), true, 30, 0));
        assertNull(FlatText.top(new Matrix4f().scale(5), true, 30, 10));
    }
}
