package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.core.world.ShapeBounds;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Whether a shape can be on the screen this frame. Only what cannot be seen is left out, so the picture is the same. */
final class ShapeSight {
    private final ShapeBounds bounds = new ShapeBounds();
    private final Matrix4f picture = new Matrix4f();
    private final FrustumIntersection view = new FrustumIntersection();
    private boolean everything = true;

    /** For frames whose picture is tilted or warped, after a hit or in a portal: every shape is drawn. */
    void everything() {
        everything = true;
    }

    void from(Matrix4fc projection, Matrix4fc rotation, double x, double y, double z) {
        view.set(picture.set(projection).mul(rotation), false);
        bounds.from(x, y, z);
        everything = false;
    }

    /** How large the picture is, which decides how large labels are. */
    void picture(double focal, int height) {
        bounds.picture(focal, height);
    }

    boolean sees(Shape shape, MarkerLook look) {
        return everything || !bounds.of(shape, look)
                || view.testAab((float) bounds.minX, (float) bounds.minY, (float) bounds.minZ,
                        (float) bounds.maxX, (float) bounds.maxY, (float) bounds.maxZ);
    }
}
