package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** A named place on one island, at a block. {@code argb} is its colour. */
@Experimental
public record Waypoint(String name, int x, int y, int z, int argb) {
    public Waypoint {
        Objects.requireNonNull(name, "name");
        if (name.isBlank() || name.length() > 32) {
            throw new IllegalArgumentException("a waypoint name has 1 to 32 characters: '" + name + "'");
        }
    }

    public Vec3 center() {
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }
}
