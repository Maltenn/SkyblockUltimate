package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class ShapeSightTest {
    private static final Matrix4f PICTURE = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9f, .05f, 1000, true);

    private static Shape label(double x, double y, double z) {
        return new Shape.Label(new Vec3(x, y, z), "Fairy Soul", -1, true, true);
    }

    private static boolean sees(ShapeSight sight, Shape shape) {
        return sight.sees(shape, MarkerLook.KEEP);
    }

    @Test
    void onlyWhatIsOutsideThePictureIsLeftOut() {
        var sight = new ShapeSight();
        // Looking along negative z from (100, 70, 100).
        sight.from(PICTURE, new Matrix4f(), 100, 70, 100);
        assertTrue(sees(sight, label(100, 70, 60)));
        assertFalse(sees(sight, label(100, 70, 140)), "behind");
        assertFalse(sees(sight, label(180, 70, 90)), "far to the side");
        // The right edge is at 40 * tan(35°) * 16 / 9 = 49.8 blocks. The middle is outside, its letters are not.
        assertTrue(sees(sight, label(152, 70, 60)));
        assertTrue(sees(sight, new Shape.Line(new Vec3(100, 70, 140), new Vec3(100, 70, 60), -1, false)),
                "a line from behind into the picture");
        assertTrue(sees(sight, new Shape.Beam(new Vec3(100, 0, 60), -1)), "a beam whose foot is below the picture");
    }

    @Test
    void turningBringsItBack() {
        var sight = new ShapeSight();
        sight.from(PICTURE, new Matrix4f().rotateY((float) Math.PI), 100, 70, 100);
        assertTrue(sees(sight, label(100, 70, 140)));
        assertFalse(sees(sight, label(100, 70, 60)));
    }

    @Test
    void aTiltedPictureLeavesNothingOut() {
        var sight = new ShapeSight();
        assertTrue(sees(sight, label(0, 0, 50)), "before the first frame");
        sight.from(PICTURE, new Matrix4f(), 0, 0, 0);
        assertFalse(sees(sight, label(0, 0, 50)));
        sight.everything();
        assertTrue(sees(sight, label(0, 0, 50)));
    }
}
