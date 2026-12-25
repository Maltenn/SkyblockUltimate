package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where the top of a text display points when it lies flat. */
final class FlatText {
    private FlatText() {}

    /**
     * @param shape the display's own transformation
     * @param turns whether the entity's rotation counts too. It does for a text that does not follow the camera.
     * @param yaw of the entity, in degrees, as is the pitch
     * @return a level unit vector, or null for a standing text
     */
    static Vec3 top(Matrix4fc shape, boolean turns, float yaw, float pitch) {
        var top = shape.transformDirection(new Vector3f(0, 1, 0));
        // In the order the game draws it: its own shape first, then the way the entity faces.
        if (turns) new Quaternionf().rotationYXZ((float) -Math.toRadians(yaw), (float) Math.toRadians(pitch), 0).transform(top);
        double flat = Math.hypot(top.x, top.z);
        // Texts are scaled, so the share of its length that lies level counts.
        return flat < .5 * top.length() || flat < 1e-6 ? null : new Vec3(top.x / flat, 0, top.z / flat);
    }
}
