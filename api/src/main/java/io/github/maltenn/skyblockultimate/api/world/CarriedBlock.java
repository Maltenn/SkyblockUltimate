package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A block an Enderman carries: the Enderman's entity id, the vanilla block id and the body that holds it.
 * {@code inSight} is the client's line of sight from the player's eyes at the latest read.
 */
@Experimental
public record CarriedBlock(int id, String block, Vec3 position, Box box, boolean inSight) {
    public CarriedBlock {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(box, "box");
    }
}
