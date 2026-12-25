package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A text the server draws lying flat close to the player, such as the arrows of worn Froggles.
 *
 * @param direction level unit vector to where the top of the text points
 */
@Experimental
public record FloatingArrow(int id, Vec3 position, Vec3 direction) {
    public FloatingArrow {
        Objects.requireNonNull(position);
        Objects.requireNonNull(direction);
    }
}
