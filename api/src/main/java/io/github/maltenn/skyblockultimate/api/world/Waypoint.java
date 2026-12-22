package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** A named place on one island, at a block. {@code argb} is its colour, with the marker's opacity as its alpha. */
@Experimental
public record Waypoint(String name, int x, int y, int z, int argb, Mark mark) {
    /** Which parts of the marker are drawn. The name always is. */
    @Experimental
    public enum Mark {
        /** A filled box and a beam. */
        FULL,
        /** A filled box. */
        BOX,
        /** The edges of the block only. */
        OUTLINE,
        /** The beam only. */
        BEAM,
        /** Nothing but the name. */
        NAME;

        public boolean box() {
            return this == FULL || this == BOX || this == OUTLINE;
        }

        public boolean beam() {
            return this == FULL || this == BEAM;
        }
    }

    public Waypoint(String name, int x, int y, int z, int argb) {
        this(name, x, y, z, argb, Mark.FULL);
    }

    public Waypoint {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(mark, "mark");
        if (name.isBlank() || name.length() > 32) {
            throw new IllegalArgumentException("a waypoint name has 1 to 32 characters: '" + name + "'");
        }
    }

    public Vec3 center() {
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }
}
