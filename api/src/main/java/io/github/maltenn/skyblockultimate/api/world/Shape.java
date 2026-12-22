package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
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

    /**
     * A box that slides once from one place to another and then stays there, drawn at its exact place
     * each frame. Blocks in front always hide it.
     * @param startMillis wall clock time the slide begins
     * @param millis how long it takes, above 0
     */
    @Experimental
    record Slide(Box from, Box to, long startMillis, int millis, int argb, boolean filled) implements Shape {
        public Slide {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
            if (millis <= 0) throw new IllegalArgumentException("A slide takes time: " + millis);
        }

        /** The box at this time: fast at first, then settling. */
        public Box at(long nowMillis) {
            if (nowMillis - startMillis >= millis) return to;
            double left = 1 - Math.max(0, nowMillis - startMillis) / (double) millis;
            double done = 1 - left * left * left;
            return new Box(mix(from.min(), to.min(), done), mix(from.max(), to.max(), done));
        }

        private static Vec3 mix(Vec3 a, Vec3 b, double t) {
            return new Vec3(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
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

    /**
     * A small bar that always faces the player, in the mod's own look, with an optional short text at
     * its right end. For a mob in plain sight: blocks in front always hide it.
     * @param fill how much of it is full, 0 to 1
     * @param argb colour of the full part and the text
     * @param marked larger, with an outline in the accent colour, for the one that matters now
     */
    @Experimental
    record Bar(Vec3 position, double fill, int argb, String text, boolean marked) implements Shape {
        public Bar {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(text, "text");
            if (!(fill >= 0 && fill <= 1)) throw new IllegalArgumentException("fill is from 0 to 1: " + fill);
        }
    }

    /**
     * The path of something thrown from the eyes, worked out again every frame so it stays with the
     * crosshair while the player turns. {@code drops} holds how far the path has fallen after 0, 1, 2…
     * blocks along the look; it is drawn from block 2 up to {@code reach}. Blocks in front hide it.
     */
    record Arc(List<Double> drops, double reach, int argb) implements Shape {
        public Arc {
            drops = List.copyOf(drops);
            if (drops.size() < 2 || drops.size() > 129) throw new IllegalArgumentException("2 to 129 drops");
            if (!(reach >= 0) || reach > drops.size() - 1) throw new IllegalArgumentException("reach outside the drops: " + reach);
        }

        /** The fall after {@code along} blocks, between the two nearest entries. */
        public double drop(double along) {
            double at = Math.clamp(along, 0, drops.size() - 1);
            int i = Math.min((int) at, drops.size() - 2);
            return drops.get(i) + (drops.get(i + 1) - drops.get(i)) * (at - i);
        }
    }

    /** A line from the crosshair to a point, following the view every frame. Blocks in front hide it. */
    record Lead(Vec3 to, int argb) implements Shape {
        public Lead {
            Objects.requireNonNull(to, "to");
        }
    }
}
