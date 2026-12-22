package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** An axis-aligned box in the world, from its lowest to its highest corner. */
@Experimental
public record Box(Vec3 min, Vec3 max) {
    public Box {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(max, "max");
        if (min.x() > max.x() || min.y() > max.y() || min.z() > max.z()) {
            throw new IllegalArgumentException("min must not be above max: " + min + " " + max);
        }
    }

    /** The box an entity of this width and height takes up when standing at {@code feet}. */
    public static Box around(Vec3 feet, double width, double height) {
        double half = width / 2;
        return new Box(feet.add(-half, 0, -half), feet.add(half, height, half));
    }

    /** A one-block box at the block that contains this position. */
    public static Box block(int x, int y, int z) {
        return new Box(new Vec3(x, y, z), new Vec3(x + 1, y + 1, z + 1));
    }

    public Box grow(double amount) {
        return new Box(min.add(-amount, -amount, -amount), max.add(amount, amount, amount));
    }

    /** Whether this position is in the box or on its edge. */
    public boolean contains(Vec3 p) {
        return p.x() >= min.x() && p.x() <= max.x() && p.y() >= min.y() && p.y() <= max.y()
                && p.z() >= min.z() && p.z() <= max.z();
    }

    public Vec3 center() {
        return new Vec3((min.x() + max.x()) / 2, (min.y() + max.y()) / 2, (min.z() + max.z()) / 2);
    }
}
