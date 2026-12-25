package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/** SkyBlock items on the ground around the player, read when asked. Client thread only. */
@Experimental
public interface GroundDrops {
    int MOST = 32;

    /** Nearest first, at most {@link #MOST}, within {@code range} blocks (clamped to 1..32). */
    default List<GroundDrop> near(double range) { return List.of(); }

    default boolean available() { return false; }
}
