package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * Something drawn in the world. A closed set: features pick from these and {@code platform} draws
 * them (docs/architecture.md section 17). Colours are ARGB, as in the HUD.
 */
@Experimental
public sealed interface Shape {
    /**
     * A box outline, or a filled box when {@code filled}. {@code throughWalls} draws it on top of
     * blocks; never use it for a box that follows a mob (Hypixel's rules: nothing hidden is revealed).
     */
    record Outline(Box box, int argb, boolean filled, boolean throughWalls) implements Shape {
        public Outline {
            Objects.requireNonNull(box, "box");
        }
    }

    /** A line between two points. */
    record Line(Vec3 from, Vec3 to, int argb, boolean throughWalls) implements Shape {
        public Line {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
        }
    }

    /**
     * A round area: a flat, lightly filled disc, or with {@code sphere} the outline of a ball.
     * Blocks in front always hide it.
     */
    record Round(Vec3 center, double radius, int argb, boolean sphere) implements Shape {
        public Round {
            Objects.requireNonNull(center, "center");
            if (!(radius > 0) || radius > 64) throw new IllegalArgumentException("radius must be above 0 and at most 64: " + radius);
        }
    }

    /** A vertical beam from {@code base} up to the sky, like a beacon's, to find a place from afar. */
    record Beam(Vec3 base, int argb) implements Shape {
        public Beam {
            Objects.requireNonNull(base, "base");
        }
    }

    /** Text that always faces the player; with {@code showDistance} the distance follows it. */
    record Label(Vec3 position, String text, int argb, boolean throughWalls, boolean showDistance) implements Shape {
        public Label {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(text, "text");
        }
    }
}
