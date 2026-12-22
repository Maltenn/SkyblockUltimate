package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** Where a path first meets a block: the index of the path point it started from, the exact point and the block's corner. */
@Experimental
public record PathHit(int segment, Vec3 point, Vec3 block) {
    public PathHit {
        Objects.requireNonNull(point);
        Objects.requireNonNull(block);
    }
}
