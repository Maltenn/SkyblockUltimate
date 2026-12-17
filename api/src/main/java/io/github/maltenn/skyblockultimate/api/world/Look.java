package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Client degrees, yaw wrapped to [-180, 180), pitch from -90 (up) to 90 (down). */
@Experimental
public record Look(float yaw, float pitch) {
    public Look {
        if (!Float.isFinite(yaw) || !(pitch >= -90 && pitch <= 90)) {
            throw new IllegalArgumentException("Invalid rotation");
        }
        yaw %= 360;
        if (yaw >= 180) yaw -= 360;
        if (yaw < -180) yaw += 360;
    }
}
