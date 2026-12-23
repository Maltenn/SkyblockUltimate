package io.github.maltenn.skyblockultimate.platform.render;

import net.minecraft.client.Camera;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Where things around the camera end up on the pixels of the screen. */
final class ScreenGrid {
    /** Graphics cards place corners on a grid of 256 steps per pixel. */
    private static final float STEP = 1 / 256f;
    /** An edge that leans more than this covers only a few pixels' centres exactly. */
    private static final float LEAN = 1 / 32f;

    /** View bobbing moves the eye by at most this much, a little rounded up. */
    private static final float BOBBING = 0.12f;

    private final Matrix4f turned = new Matrix4f();
    private final Matrix4f projected = new Matrix4f();
    private final float[] half = new float[2];
    private final Vector3f way = new Vector3f();
    private final Vector4f place = new Vector4f();
    private float reach = BackFaces.EYE_MOVES;

    /** For one frame: how the camera is turned, the same with its projection, and the picture's size in pixels. */
    void set(Matrix4fc rotation, Matrix4fc rotationAndProjection, int width, int height) {
        turned.set(rotation);
        projected.set(rotationAndProjection);
        half[0] = width / 2f;
        half[1] = height / 2f;
        // The camera's turn does not change how long these rows are: one over how far the picture's edges lean out.
        Matrix4f p = projected;
        float across = p.m00() * p.m00() + p.m10() * p.m10() + p.m20() * p.m20();
        float up = p.m01() * p.m01() + p.m11() * p.m11() + p.m21() * p.m21();
        float corner = Camera.PROJECTION_Z_NEAR * (float) Math.sqrt(1 + 1 / across + 1 / up);
        reach = Math.max(BackFaces.EYE_MOVES, corner + BOBBING);
    }

    /** Beyond this distance from the eye nothing is cut off for being too near, not even in a corner of the picture. */
    float reach() {
        return reach;
    }

    /** 0 when lines this way run up and down on the screen, 1 when they run from side to side, else -1. */
    int straight(float x, float y, float z) {
        turned.transformDirection(way.set(x, y, z));
        float all = 1e-3f * (Math.abs(way.x) + Math.abs(way.y) + Math.abs(way.z));
        if (Math.abs(way.z) > all) return -1;
        return Math.abs(way.x) <= all ? 0 : Math.abs(way.y) <= all ? 1 : -1;
    }

    /** The pixel column (0) or row (1) of a corner, or NaN behind the camera. */
    float pixel(Matrix4fc pose, float[] corner, int across) {
        pose.transform(place.set(corner[0], corner[1], corner[2], 1));
        projected.transform(place);
        return place.w > 0 ? (place.get(across) / place.w + 1) * half[across] : Float.NaN;
    }

    /** Whether an edge between these two places goes through the centres of a line of pixels. */
    static boolean meetsCentre(float from, float to) {
        if (!(Math.abs(from - to) < LEAN)) return false;
        double low = Math.min(from, to) - 1.5 * STEP - 0.5;
        double high = Math.max(from, to) + 1.5 * STEP - 0.5;
        return Math.floor(high) >= low;
    }
}
