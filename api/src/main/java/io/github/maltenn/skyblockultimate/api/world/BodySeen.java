package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** Visible living body with its vanilla type id and lower-case variant (shulker dye, otherwise empty). */
@Experimental
public record BodySeen(int id, String type, String variant, Vec3 position, Box box) {
    public BodySeen {
        Objects.requireNonNull(type);
        Objects.requireNonNull(variant);
        Objects.requireNonNull(position);
        Objects.requireNonNull(box);
    }
}
