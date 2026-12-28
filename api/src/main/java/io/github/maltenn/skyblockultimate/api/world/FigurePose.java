package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Map;
import java.util.Objects;

/**
 * How a figure stands in one tick.
 *
 * @param feet the point between its feet
 * @param yaw where it looks, in the game's degrees: 0 is south, 90 west
 * @param opacity 0 to 1; a figure at 0 is not drawn
 * @param scale 1 for the size of its model
 * @param turns by part name, only for parts that are not at rest
 */
@Experimental
public record FigurePose(Vec3 feet, double yaw, double opacity, double scale, Map<String, Turn> turns) {
    public FigurePose {
        Objects.requireNonNull(feet, "feet");
        if (!Double.isFinite(yaw)) throw new IllegalArgumentException("yaw: " + yaw);
        if (!(opacity >= 0 && opacity <= 1)) throw new IllegalArgumentException("opacity is from 0 to 1: " + opacity);
        if (!(scale > 0 && scale <= 8)) throw new IllegalArgumentException("scale is above 0 and at most 8: " + scale);
        turns = Map.copyOf(turns);
    }

    /**
     * A part away from rest.
     *
     * @param pitch degrees; above 0 it nods forward
     * @param yaw degrees; above 0 it turns to the figure's right
     * @param roll degrees; above 0 its top leans to the figure's right
     * @param shift pixels from where its pivot is at rest
     */
    @Experimental
    public record Turn(double pitch, double yaw, double roll, Vec3 shift) {
        public static final Turn REST = new Turn(0, 0, 0, new Vec3(0, 0, 0));

        public Turn {
            if (!Double.isFinite(pitch + yaw + roll)) throw new IllegalArgumentException("A turn needs numbers");
            Objects.requireNonNull(shift, "shift");
        }

        public static Turn of(double pitch, double yaw, double roll) {
            return new Turn(pitch, yaw, roll, REST.shift);
        }
    }
}
